
import 'dart:io';
import 'package:archive/archive.dart';
import 'package:cross_file/cross_file.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:gal/gal.dart';
import 'package:image/image.dart' as img;
import 'package:image_picker/image_picker.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(const BatchFilterApp());
}

class BatchFilterApp extends StatelessWidget {
  const BatchFilterApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'BatchFilter Studio',
    debugShowCheckedModeBanner: false,
    theme: ThemeData(
      useMaterial3: true,
      brightness: Brightness.dark,
      colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFFB7F36B), brightness: Brightness.dark),
      scaffoldBackgroundColor: const Color(0xFF0D100E),
    ),
    home: const BatchFilterHome(),
  );
}

class PhotoItem {
  PhotoItem(this.name, this.source);
  final String name;
  final File source;
  File? edited;
}

class BatchFilterHome extends StatefulWidget {
  const BatchFilterHome({super.key});
  @override
  State<BatchFilterHome> createState() => _BatchFilterHomeState();
}

class _BatchFilterHomeState extends State<BatchFilterHome> {
  final _picker = ImagePicker();
  final List<PhotoItem> _photos = [];
  static const _filters = ['Original', 'Warm', 'Cool', 'Mono', 'Vintage', 'Vivid', 'Bright'];
  String _filter = 'Warm';
  double _strength = 0.72;
  bool _busy = false;
  int _done = 0;
  int _failed = 0;

  int get _ready => _photos.where((p) => p.edited != null).length;
  bool get _hasResults => _ready > 0;
  bool get _allReady => _photos.isNotEmpty && _ready == _photos.length;

  Future<Directory> _directory(String name) async {
    final root = await getApplicationSupportDirectory();
    final dir = Directory('${root.path}/batch_filter/${name}');
    await dir.create(recursive: true);
    return dir;
  }

  void _notify(String value) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)..hideCurrentSnackBar()..showSnackBar(SnackBar(content: Text(value)));
  }

  Future<void> _pick() async {
    if (_busy) return;
    try {
      final picked = await _picker.pickMultiImage(imageQuality: 100);
      if (picked.isEmpty) return;
      final dir = await _directory('source');
      final id = DateTime.now().microsecondsSinceEpoch;
      final start = _photos.length;
      final additions = <PhotoItem>[];
      for (var i = 0; i < picked.length; i++) {
        final extMatch = RegExp(r'\.([a-zA-Z0-9]{2,5})$').firstMatch(picked[i].name);
        final ext = extMatch?.group(1)?.toLowerCase() ?? 'jpg';
        final file = File('${dir.path}/${id}_${i}.$ext');
        await file.writeAsBytes(await picked[i].readAsBytes(), flush: true);
        additions.add(PhotoItem('Photo ${start + i + 1}', file));
      }
      if (!mounted) return;
      setState(() { _photos.addAll(additions); _done = 0; _failed = 0; });
      _notify('${additions.length} picture(s) added.');
    } catch (e) {
      _notify('Could not select pictures: $e');
    }
  }

  void _change({String? filter, double? strength}) {
    if (_busy) return;
    setState(() {
      if (filter != null) _filter = filter;
      if (strength != null) _strength = strength;
      for (final p in _photos) { p.edited = null; }
      _done = 0;
      _failed = 0;
    });
  }

  Future<void> _apply() async {
    if (_busy || _photos.isEmpty) return;
    setState(() {
      _busy = true;
      _done = 0;
      _failed = 0;
      for (final p in _photos) { p.edited = null; }
    });
    try {
      final out = await _directory('export/${DateTime.now().millisecondsSinceEpoch}');
      for (var i = 0; i < _photos.length; i++) {
        final photo = _photos[i];
        final originalExt = photo.source.path.toLowerCase();
        final ext = (originalExt.endsWith('.png') || originalExt.endsWith('.webp') || originalExt.endsWith('.gif')) ? '.png' : '.jpg';
        final target = '${out.path}/${(i + 1).toString().padLeft(3, '0')}_${_filter.toLowerCase()}_photo_${i + 1}$ext';
        try {
          await compute<Map<String, Object>, String>(_processImage, {
            'input': photo.source.path,
            'output': target,
            'filter': _filter,
            'strength': _strength,
          });
          photo.edited = File(target);
        } catch (_) {
          _failed++;
        }
        if (!mounted) return;
        setState(() => _done = i + 1);
      }
      _notify(_failed == 0 ? 'Done — $_ready photos are ready.' : '$_ready ready; $_failed skipped.');
    } catch (e) {
      _notify('Processing failed: $e');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _save() async {
    if (_busy || !_hasResults) return;
    setState(() { _busy = true; _done = 0; });
    var saved = 0;
    var failed = 0;
    final ready = _photos.where((p) => p.edited != null).toList();
    try {
      for (var i = 0; i < ready.length; i++) {
        try {
          await Gal.putImage(ready[i].edited!.path, album: 'BatchFilter Studio');
          saved++;
        } catch (_) { failed++; }
        if (!mounted) return;
        setState(() => _done = i + 1);
      }
      _notify(failed == 0 ? '$saved saved to Gallery.' : '$saved saved; $failed failed.');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _export() async {
    if (_busy || !_hasResults) return;
    setState(() => _busy = true);
    try {
      final archive = Archive();
      for (final p in _photos.where((p) => p.edited != null)) {
        final bytes = await p.edited!.readAsBytes();
        archive.addFile(ArchiveFile(p.edited!.uri.pathSegments.last, bytes.length, bytes));
      }
      final encoded = ZipEncoder().encodeBytes(archive);
      final temp = await getTemporaryDirectory();
      final zip = File('${temp.path}/batch_filter_${DateTime.now().millisecondsSinceEpoch}.zip');
      await zip.writeAsBytes(encoded, flush: true);
      await SharePlus.instance.share(ShareParams(
        title: 'BatchFilter Studio',
        text: 'Edited photo batch',
        files: [XFile(zip.path)],
      ));
    } catch (e) {
      _notify('Export failed: $e');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final accent = Theme.of(context).colorScheme.primary;
    final progress = _photos.isEmpty ? 0.0 : _done / _photos.length;
    return Scaffold(
      appBar: AppBar(
        title: const Text('BatchFilter', style: TextStyle(fontWeight: FontWeight.w800)),
        actions: [
          if (_photos.isNotEmpty)
            TextButton(
              onPressed: _busy ? null : () => setState(() { _photos.clear(); _done = 0; }),
              child: const Text('Clear'),
            ),
        ],
      ),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.all(18),
          children: [
            const Text('One look. Every photo.', style: TextStyle(fontSize: 29, fontWeight: FontWeight.w800)),
            const SizedBox(height: 7),
            const Text('Apply one consistent finish to 10, 20, 50 or more pictures — offline on your phone.',
                style: TextStyle(color: Colors.white60, height: 1.4)),
            const SizedBox(height: 18),
            Card(
              child: ListTile(
                leading: Icon(Icons.add_photo_alternate_outlined, color: accent, size: 32),
                title: const Text('Choose pictures', style: TextStyle(fontWeight: FontWeight.w800)),
                subtitle: const Text('Select multiple images. Add more any time.'),
                trailing: const Icon(Icons.chevron_right),
                onTap: _busy ? null : _pick,
              ),
            ),
            const SizedBox(height: 20),
            const Text('CHOOSE A FILTER', style: TextStyle(fontWeight: FontWeight.w800)),
            const SizedBox(height: 10),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: _filters.map((f) => ChoiceChip(
                label: Text(f),
                selected: _filter == f,
                showCheckmark: false,
                onSelected: _busy ? null : (_) => _change(filter: f),
              )).toList(),
            ),
            const SizedBox(height: 16),
            Card(
              child: Padding(
                padding: const EdgeInsets.all(14),
                child: Column(children: [
                  Row(children: [
                    const Expanded(child: Text('Filter strength')),
                    Text('${(_strength * 100).round()}%', style: TextStyle(color: accent, fontWeight: FontWeight.bold)),
                  ]),
                  Slider(
                    value: _strength,
                    min: 0,
                    max: 1,
                    divisions: 20,
                    onChanged: _busy || _filter == 'Original' ? null : (v) => _change(strength: v),
                  ),
                ]),
              ),
            ),
            const SizedBox(height: 20),
            Row(children: [
              const Expanded(child: Text('YOUR BATCH', style: TextStyle(fontWeight: FontWeight.w800))),
              Text('${_photos.length} selected', style: const TextStyle(color: Colors.white60)),
            ]),
            const SizedBox(height: 10),
            if (_photos.isEmpty)
              const Padding(
                padding: EdgeInsets.all(24),
                child: Column(children: [
                  Icon(Icons.collections_outlined, size: 34, color: Colors.white38),
                  SizedBox(height: 8),
                  Text('No pictures selected'),
                ]),
              )
            else
              GridView.builder(
                shrinkWrap: true,
                physics: const NeverScrollableScrollPhysics(),
                itemCount: _photos.length,
                gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                  crossAxisCount: 3, crossAxisSpacing: 8, mainAxisSpacing: 8,
                ),
                itemBuilder: (context, index) {
                  final p = _photos[index];
                  return ClipRRect(
                    borderRadius: BorderRadius.circular(12),
                    child: Image.file(p.edited ?? p.source, fit: BoxFit.cover),
                  );
                },
              ),
            if (_busy) ...[
              const SizedBox(height: 16),
              LinearProgressIndicator(value: progress),
              const SizedBox(height: 6),
              Text('Processing/saving $_done of ${_photos.length}', style: const TextStyle(color: Colors.white60, fontSize: 12)),
            ],
            if (_hasResults && !_busy) ...[
              const SizedBox(height: 16),
              Row(children: [
                Expanded(child: OutlinedButton.icon(onPressed: _save, icon: const Icon(Icons.photo_library_outlined), label: Text('Save $_ready'))),
                const SizedBox(width: 8),
                Expanded(child: FilledButton.icon(onPressed: _export, icon: const Icon(Icons.archive_outlined), label: const Text('Export ZIP'))),
              ]),
            ],
          ],
        ),
      ),
      bottomNavigationBar: _photos.isNotEmpty && !_allReady
          ? SafeArea(
              child: Padding(
                padding: const EdgeInsets.fromLTRB(18, 8, 18, 12),
                child: FilledButton.icon(
                  onPressed: _busy ? null : _apply,
                  icon: const Icon(Icons.auto_awesome),
                  label: Text(_busy ? 'Please wait…' : 'Apply $_filter to ' + _photos.length.toString() + ' photos'),
                  style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52), backgroundColor: accent, foregroundColor: const Color(0xFF17200F)),
                ),
              ),
            )
          : null,
    );
  }
}

String _processImage(Map<String, Object> args) {
  final input = File(args['input']! as String);
  final output = args['output']! as String;
  final filter = args['filter']! as String;
  final strength = (args['strength']! as num).toDouble().clamp(0.0, 1.0).toDouble();
  final decoded = img.decodeImage(input.readAsBytesSync());
  if (decoded == null) throw const FormatException('Unsupported or damaged image');
  final image = img.bakeOrientation(decoded);
  if (filter != 'Original' && strength > 0) {
    for (final px in image) {
      final r = px.r.toDouble(), g = px.g.toDouble(), b = px.b.toDouble();
      final y = 0.299 * r + 0.587 * g + 0.114 * b;
      var nr = r, ng = g, nb = b;
      switch (filter) {
        case 'Warm': nr = r + 28; ng = g + 8; nb = b - 17; break;
        case 'Cool': nr = r - 13; ng = g + 3; nb = b + 24; break;
        case 'Mono': nr = y; ng = y; nb = y; break;
        case 'Vintage':
          nr = 0.393 * r + 0.769 * g + 0.189 * b + 7;
          ng = 0.349 * r + 0.686 * g + 0.168 * b + 4;
          nb = 0.272 * r + 0.534 * g + 0.131 * b;
          nr = nr * 0.96 + 8; ng = ng * 0.96 + 6; nb = nb * 0.96 + 5; break;
        case 'Vivid':
          nr = y + (r - y) * 1.55; ng = y + (g - y) * 1.55; nb = y + (b - y) * 1.55; break;
        case 'Bright': nr = r * 1.13 + 12; ng = g * 1.13 + 12; nb = b * 1.13 + 12; break;
      }
      px..r = _mix(r, nr, strength)..g = _mix(g, ng, strength)..b = _mix(b, nb, strength);
    }
  }
  final lower = input.path.toLowerCase();
  final bytes = (lower.endsWith('.png') || lower.endsWith('.webp') || lower.endsWith('.gif'))
      ? img.encodePng(image)
      : img.encodeJpg(image, quality: 94);
  File(output).writeAsBytesSync(bytes, flush: true);
  return output;
}

num _mix(double a, double b, double t) => (a + (b - a) * t).clamp(0, 255);
