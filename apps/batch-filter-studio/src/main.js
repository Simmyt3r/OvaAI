import { Capacitor } from '@capacitor/core';
import { Filesystem, Directory } from '@capacitor/filesystem';
import { Share } from '@capacitor/share';
import { Media } from '@capacitor-community/media';
import JSZip from 'jszip';
import './style.css';

const $ = (selector) => document.querySelector(selector);
const photoInput = $('#photo-input');
const photoGrid = $('#photo-grid');
const addPhotosButton = $('#add-photos-btn');
const applyButton = $('#apply-btn');
const applyLabel = $('#apply-label');
const clearButton = $('#clear-btn');
const saveButton = $('#save-btn');
const zipButton = $('#zip-btn');
const progressPanel = $('#progress-panel');
const progressTitle = $('#progress-title');
const progressCount = $('#progress-count');
const progressFill = $('#progress-fill');
const progressDetail = $('#progress-detail');
const exportPanel = $('#export-panel');
const busyOverlay = $('#busy-overlay');
const busyLabel = $('#busy-label');
const toastElement = $('#toast');
const nativeApp = Capacitor.isNativePlatform();
const albumName = 'BatchFilter Studio';

const presets = {
  Original: 'none',
  Warm: 'sepia(0.17) saturate(1.15) hue-rotate(-7deg) contrast(1.02)',
  Cool: 'saturate(0.96) hue-rotate(13deg) contrast(1.03)',
  Mono: 'grayscale(1) contrast(1.08)',
  Vintage: 'sepia(0.38) saturate(0.78) contrast(0.93) brightness(1.04)',
  Vivid: 'saturate(1.55) contrast(1.08)',
  Bright: 'brightness(1.14) contrast(1.04) saturate(1.04)'
};

let selectedPhotos = [];
let activeFilter = 'Warm';
let strength = 0.72;
let isBusy = false;
let toastTimer = null;
let cacheFolder = 'batch-filter-studio/session-' + Date.now();

function showToast(message) {
  toastElement.textContent = message;
  toastElement.classList.add('show');
  if (toastTimer) window.clearTimeout(toastTimer);
  toastTimer = window.setTimeout(() => toastElement.classList.remove('show'), 3000);
}

function setBusy(value, label) {
  isBusy = value;
  busyOverlay.hidden = !value;
  if (label) busyLabel.textContent = label;
  updateUi();
}

function revokeObjectUrl(value) {
  if (value && value.startsWith('blob:')) URL.revokeObjectURL(value);
}

function clearPhotoResult(photo) {
  if (photo.result) {
    revokeObjectUrl(photo.result.previewUrl);
    photo.result = null;
  }
  photo.error = '';
}

function clearAllResults() {
  selectedPhotos.forEach(clearPhotoResult);
  renderGrid();
  updateUi();
}

function updateUi() {
  const total = selectedPhotos.length;
  const ready = selectedPhotos.filter((photo) => photo.result).length;
  $('#selected-count').textContent = total + (total === 1 ? ' selected' : ' selected');
  $('#selected-filter-name').textContent = activeFilter;
  $('#strength-value').textContent = Math.round(strength * 100) + '%';
  $('#ready-count').textContent = ready + ' ready';
  clearButton.disabled = isBusy || total === 0;
  addPhotosButton.disabled = isBusy;
  photoInput.disabled = isBusy;
  $('#strength-range').disabled = isBusy;
  document.querySelectorAll('.filter-chip').forEach((chip) => { chip.disabled = isBusy; });
  applyButton.disabled = isBusy || total === 0;
  applyLabel.textContent = (ready === total && total > 0 ? 'Reapply ' : 'Apply ') + activeFilter + ' to ' + total + ' photos';
  exportPanel.hidden = ready === 0;
  saveButton.disabled = isBusy || ready === 0;
  zipButton.disabled = isBusy || ready === 0;
}

function renderGrid() {
  photoGrid.replaceChildren();
  if (selectedPhotos.length === 0) {
    const empty = document.createElement('div');
    empty.className = 'empty-state';
    const icon = document.createElement('div');
    icon.className = 'empty-icon';
    icon.textContent = '▧';
    const title = document.createElement('strong');
    title.textContent = 'Your batch will appear here';
    const message = document.createElement('span');
    message.textContent = 'Select photos from your device to get started.';
    empty.append(icon, title, message);
    photoGrid.append(empty);
    return;
  }

  selectedPhotos.forEach((photo, index) => {
    const card = document.createElement('article');
    card.className = 'photo-card';

    const image = document.createElement('img');
    image.alt = photo.name;
    image.loading = 'lazy';
    image.src = photo.result ? photo.result.previewUrl : photo.previewUrl;
    card.append(image);

    if (photo.result) {
      const tag = document.createElement('span');
      tag.className = 'edited-tag';
      tag.textContent = 'Edited';
      card.append(tag);
    } else if (photo.error) {
      const tag = document.createElement('span');
      tag.className = 'edited-tag';
      tag.style.background = '#f0a48e';
      tag.style.color = '#30160f';
      tag.textContent = 'Skipped';
      card.append(tag);
    }

    const number = document.createElement('span');
    number.className = 'photo-index';
    number.textContent = String(index + 1).padStart(2, '0');
    card.append(number);

    const remove = document.createElement('button');
    remove.className = 'remove-photo';
    remove.type = 'button';
    remove.textContent = '×';
    remove.setAttribute('aria-label', 'Remove ' + photo.name);
    remove.disabled = isBusy;
    remove.addEventListener('click', () => {
      if (isBusy) return;
      revokeObjectUrl(photo.previewUrl);
      clearPhotoResult(photo);
      selectedPhotos = selectedPhotos.filter((item) => item !== photo);
      renderGrid();
      updateUi();
    });
    card.append(remove);
    photoGrid.append(card);
  });
}

function addPhotoFiles(files) {
  const allowed = Array.from(files).filter((file) => file.type.startsWith('image/'));
  const additions = allowed.map((file) => ({
    id: (window.crypto && crypto.randomUUID) ? crypto.randomUUID() : String(Date.now()) + Math.random(),
    file,
    name: file.name || 'Photo',
    previewUrl: URL.createObjectURL(file),
    result: null,
    error: ''
  }));
  selectedPhotos = selectedPhotos.concat(additions);
  renderGrid();
  updateUi();
  if (additions.length) showToast(additions.length + (additions.length === 1 ? ' photo added.' : ' photos added.'));
  if (files.length !== allowed.length) showToast('Some selected files were not recognized as images.');
}

function updateProgress(done, total, title, detail) {
  progressPanel.hidden = false;
  progressTitle.textContent = title;
  progressCount.textContent = done + ' / ' + total;
  progressFill.style.width = (total ? (done / total) * 100 : 0) + '%';
  progressDetail.textContent = detail || 'Photos are processed one at a time to keep memory use manageable.';
}

function blobToBase64(blob) {
  return blob.arrayBuffer().then((buffer) => {
    const bytes = new Uint8Array(buffer);
    const chunkSize = 0x8000;
    let binary = '';
    for (let offset = 0; offset < bytes.length; offset += chunkSize) {
      binary += String.fromCharCode.apply(null, bytes.subarray(offset, Math.min(offset + chunkSize, bytes.length)));
    }
    return btoa(binary);
  });
}

function getOutputExtension(mime) {
  if (mime === 'image/png') return 'png';
  if (mime === 'image/webp') return 'webp';
  return 'jpg';
}

function getOriginalExtension(file) {
  const match = file.name.match(/\.([^.]+)$/);
  if (match) return match[1].toLowerCase();
  return (file.type.split('/')[1] || 'jpg').replace('jpeg', 'jpg');
}

function cleanBaseName(filename) {
  return filename.replace(/\.[^.]+$/, '').replace(/[^a-zA-Z0-9_-]+/g, '_').replace(/^_+|_+$/g, '').slice(0, 60) || 'photo';
}

async function filteredBlob(file, filter, amount) {
  if (filter === 'Original' || amount <= 0) return file;

  const sourceUrl = URL.createObjectURL(file);
  const image = new Image();
  image.decoding = 'async';
  image.src = sourceUrl;

  try {
    await image.decode();
    const canvas = document.createElement('canvas');
    canvas.width = image.naturalWidth;
    canvas.height = image.naturalHeight;
    const context = canvas.getContext('2d', { alpha: file.type === 'image/png', willReadFrequently: false });
    if (!context) throw new Error('This device could not create an image editing canvas.');

    context.drawImage(image, 0, 0);
    context.save();
    context.filter = presets[filter] || 'none';
    context.globalAlpha = amount;
    context.drawImage(image, 0, 0);
    context.restore();
    context.filter = 'none';

    const preferredType = file.type === 'image/png' ? 'image/png' :
      (file.type === 'image/webp' ? 'image/webp' : 'image/jpeg');
    const blob = await new Promise((resolve, reject) => {
      canvas.toBlob((value) => value ? resolve(value) : reject(new Error('The phone could not export this image.')), preferredType, 0.94);
    });
    canvas.width = 1;
    canvas.height = 1;
    return blob;
  } finally {
    URL.revokeObjectURL(sourceUrl);
  }
}

async function persistResult(blob, filename) {
  if (!nativeApp) {
    return { blob, name: filename, previewUrl: URL.createObjectURL(blob), uri: null, path: null };
  }

  const base64 = await blobToBase64(blob);
  const path = cacheFolder + '/' + filename;
  const written = await Filesystem.writeFile({
    path,
    data: base64,
    directory: Directory.Cache,
    recursive: true
  });
  return {
    name: filename,
    path,
    uri: written.uri,
    previewUrl: Capacitor.convertFileSrc(written.uri),
    blob: null
  };
}

async function processBatch() {
  if (isBusy || selectedPhotos.length === 0) return;
  selectedPhotos.forEach(clearPhotoResult);
  progressPanel.hidden = false;
  updateProgress(0, selectedPhotos.length, 'Applying ' + activeFilter, 'Working locally on your phone. Keep the app open until the batch finishes.');
  setBusy(true, 'Preparing photo batch…');

  try {
    if (nativeApp) {
      await Filesystem.mkdir({ path: cacheFolder, directory: Directory.Cache, recursive: true });
    }

    let completed = 0;
    let skipped = 0;
    for (let index = 0; index < selectedPhotos.length; index += 1) {
      const photo = selectedPhotos[index];
      try {
        setBusy(true, 'Editing photo ' + (index + 1) + ' of ' + selectedPhotos.length);
        const blob = await filteredBlob(photo.file, activeFilter, strength);
        const unchanged = activeFilter === 'Original' || strength <= 0;
        const extension = unchanged ? getOriginalExtension(photo.file) : getOutputExtension(blob.type);
        const filename = String(index + 1).padStart(3, '0') + '_' + cleanBaseName(photo.name) + '_' + activeFilter.toLowerCase() + '.' + extension;
        photo.result = await persistResult(blob, filename);
        photo.error = '';
        completed += 1;
      } catch (error) {
        photo.error = error && error.message ? error.message : 'Could not process this image';
        skipped += 1;
      }
      updateProgress(index + 1, selectedPhotos.length, 'Applying ' + activeFilter, completed + ' ready' + (skipped ? ', ' + skipped + ' skipped' : '') + '.');
      renderGrid();
      updateUi();
      await new Promise((resolve) => requestAnimationFrame(() => resolve()));
    }

    progressTitle.textContent = 'Batch processing complete';
    progressDetail.textContent = completed + ' photo(s) ready' + (skipped ? '; ' + skipped + ' could not be processed.' : '.');
    showToast(completed + ' edited photo(s) ready for export.');
  } catch (error) {
    showToast('Processing stopped: ' + (error && error.message ? error.message : 'Unexpected error'));
  } finally {
    setBusy(false);
    renderGrid();
    updateUi();
  }
}

async function getGalleryAlbumIdentifier() {
  let response = await Media.getAlbums();
  let album = response.albums.find((entry) => entry.name === albumName);
  if (!album) {
    await Media.createAlbum({ name: albumName });
    response = await Media.getAlbums();
    album = response.albums.find((entry) => entry.name === albumName);
  }
  if (!album) throw new Error('The Gallery album could not be created. Check photo permissions and try again.');
  return album.identifier;
}

function downloadInBrowser(blob, filename) {
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = filename;
  document.body.append(anchor);
  anchor.click();
  anchor.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 1500);
}

async function saveToGallery() {
  const ready = selectedPhotos.filter((photo) => photo.result);
  if (isBusy || ready.length === 0) return;

  setBusy(true, 'Preparing Gallery export…');
  updateProgress(0, ready.length, 'Saving to Gallery', 'Saving edited copies to the BatchFilter Studio album.');
  try {
    if (nativeApp) {
      const albumIdentifier = await getGalleryAlbumIdentifier();
      let saved = 0;
      let failed = 0;
      for (let index = 0; index < ready.length; index += 1) {
        const result = ready[index].result;
        const baseName = result.name.replace(/\\.[^.]+$/, '');
        try {
          await Media.savePhoto({
            path: result.uri,
            albumIdentifier,
            fileName: baseName
          });
          saved += 1;
        } catch (_) {
          failed += 1;
        }
        updateProgress(index + 1, ready.length, 'Saving to Gallery', saved + ' saved' + (failed ? ', ' + failed + ' failed' : '') + '.');
      }
      if (failed) showToast(saved + ' saved; ' + failed + ' could not be saved.');
      else showToast(saved + ' photo(s) saved to your Gallery.');
    } else {
      ready.forEach((photo) => downloadInBrowser(photo.result.blob, photo.result.name));
      showToast(ready.length + ' photo(s) downloaded.');
    }
  } catch (error) {
    showToast('Gallery save failed: ' + (error && error.message ? error.message : 'Check photo access.'));
  } finally {
    setBusy(false);
  }
}

async function exportZip() {
  const ready = selectedPhotos.filter((photo) => photo.result);
  if (isBusy || ready.length === 0) return;

  setBusy(true, 'Preparing ZIP archive…');
  updateProgress(0, ready.length, 'Creating your ZIP', 'Collecting the finished photos into one archive.');
  try {
    const zip = new JSZip();
    for (let index = 0; index < ready.length; index += 1) {
      const result = ready[index].result;
      if (nativeApp) {
        const stored = await Filesystem.readFile({ path: result.path, directory: Directory.Cache });
        zip.file(result.name, stored.data, { base64: true });
      } else {
        zip.file(result.name, result.blob);
      }
      updateProgress(index + 1, ready.length, 'Creating your ZIP', 'Added ' + (index + 1) + ' of ' + ready.length + ' photos.');
    }

    if (nativeApp) {
      const base64 = await zip.generateAsync({
        type: 'base64',
        compression: 'DEFLATE',
        compressionOptions: { level: 6 }
      }, (metadata) => {
        progressDetail.textContent = 'Compressing archive: ' + Math.round(metadata.percent) + '%';
      });
      const zipPath = cacheFolder + '/BatchFilter-Studio-' + Date.now() + '.zip';
      const saved = await Filesystem.writeFile({ path: zipPath, data: base64, directory: Directory.Cache, recursive: true });
      await Share.share({
        title: 'BatchFilter Studio export',
        text: ready.length + ' edited photo(s)',
        files: [saved.uri],
        dialogTitle: 'Share edited photos'
      });
      showToast('ZIP archive is ready to share.');
    } else {
      const blob = await zip.generateAsync({
        type: 'blob',
        compression: 'DEFLATE',
        compressionOptions: { level: 6 }
      }, (metadata) => {
        progressDetail.textContent = 'Compressing archive: ' + Math.round(metadata.percent) + '%';
      });
      downloadInBrowser(blob, 'BatchFilter-Studio-' + Date.now() + '.zip');
      showToast('ZIP archive downloaded.');
    }
  } catch (error) {
    showToast('ZIP export failed: ' + (error && error.message ? error.message : 'Unexpected error'));
  } finally {
    setBusy(false);
  }
}

addPhotosButton.addEventListener('click', () => {
  if (!isBusy) photoInput.click();
});
photoInput.addEventListener('change', (event) => {
  addPhotoFiles(event.target.files || []);
  photoInput.value = '';
});

$('#filter-grid').addEventListener('click', (event) => {
  const button = event.target.closest('[data-filter]');
  if (!button || isBusy) return;
  activeFilter = button.dataset.filter;
  document.querySelectorAll('.filter-chip').forEach((chip) => chip.classList.toggle('is-active', chip === button));
  clearAllResults();
  updateUi();
});

$('#strength-range').addEventListener('input', (event) => {
  strength = Number(event.target.value) / 100;
  if (selectedPhotos.some((photo) => photo.result)) clearAllResults();
  updateUi();
});

applyButton.addEventListener('click', processBatch);
clearButton.addEventListener('click', () => {
  if (isBusy) return;
  selectedPhotos.forEach((photo) => {
    revokeObjectUrl(photo.previewUrl);
    clearPhotoResult(photo);
  });
  selectedPhotos = [];
  progressPanel.hidden = true;
  renderGrid();
  updateUi();
  showToast('Batch cleared.');
});
saveButton.addEventListener('click', saveToGallery);
zipButton.addEventListener('click', exportZip);

renderGrid();
updateUi();
if (!nativeApp) {
  document.querySelector('.privacy-note').textContent = 'Web preview mode. For Gallery saving and Android file sharing, install the Capacitor APK built by GitHub Actions.';
}
