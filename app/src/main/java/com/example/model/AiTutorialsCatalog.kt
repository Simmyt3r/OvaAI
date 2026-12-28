package com.example.model

data class PhoneBasicStep(
    val id: String,
    val title: String,
    val explanation: String
)

data class AiToolTutorial(
    val id: String,
    val toolName: String,
    val nickname: String,
    val badge: String,
    val whereToFind: String,
    val costNote: String,
    val eli5Analogy: String,
    val bestFor: String,
    val steps: List<String>,
    val kidTip: String,
    val starterPrompt: String
)

enum class PromptCategory(val label: String) {
    ALL("All (24)"),
    PORTRAITS("People & Selfies"),
    BACKGROUNDS("Change Background"),
    BUSINESS("Shop & Business"),
    RESTORE("Fix Old Photos"),
    CREATIVE("Fun & Art")
}

data class ImageEditPrompt(
    val id: String,
    val title: String,
    val category: PromptCategory,
    val eli5Summary: String,
    val recommendedTool: String,
    val promptText: String
)

enum class VideoPromptCategory(val label: String) {
    ALL("All (8)"),
    BUSINESS("Shop & Ads"),
    PHOTO_TO_VIDEO("Animate Photo"),
    SOCIAL("Reels & Status"),
    STORY("Fun & Story")
}

data class VideoEditPrompt(
    val id: String,
    val title: String,
    val category: VideoPromptCategory,
    val eli5Summary: String,
    val recommendedTool: String,
    val promptText: String
)

object AiTutorialsCatalog {

    val zeroTechBasics: List<PhoneBasicStep> = listOf(
        PhoneBasicStep(
            id = "what_is_ai",
            title = "1. What is AI photo editing?",
            explanation = "No computer or tech training needed! You pick a picture from your phone and send a normal message (just like chatting on WhatsApp) telling an AI app what you want changed."
        ),
        PhoneBasicStep(
            id = "what_is_prompt",
            title = "2. What is a \"Prompt\"?",
            explanation = "A \"prompt\" is just the everyday sentence you type to tell the AI app what to do. We already wrote 24 ready-made sentences here so you never have to guess!"
        ),
        PhoneBasicStep(
            id = "copy_paste",
            title = "3. How to Copy & Paste on your phone",
            explanation = "Tap any gold \"Copy words\" button in this app (your phone quietly remembers the words). Next, open Gemini or ChatGPT, tap the empty typing box, press and hold your finger for 1 second, and tap \"Paste\"."
        ),
        PhoneBasicStep(
            id = "save_photo",
            title = "4. How to save your finished picture",
            explanation = "When the AI shows your new photo, tap the little down-arrow icon (or press your finger on the photo and tap \"Save image\"). It goes straight into your phone's Gallery!"
        )
    )

    val toolTutorials: List<AiToolTutorial> = listOf(
        AiToolTutorial(
            id = "gemini",
            toolName = "Google Gemini",
            nickname = "The Friendly Picture Helper",
            badge = "Easiest First App",
            whereToFind = "Free app on Play Store / App Store (search \"Google Gemini\") or open gemini.google.com in Chrome/Safari",
            costNote = "Free to try with your Google account",
            eli5Analogy = "Imagine chatting with a very smart painter friend on WhatsApp. You send them a photo from your phone and say in plain words what you want changed — if you want a blue shirt instead of red, you just reply and ask!",
            bestFor = "Natural-looking portraits, Sunday/party outfits, clean business flyers, and easy back-and-forth fixes.",
            steps = listOf(
                "Install the free \"Google Gemini\" app from your phone's Play Store (Android) or App Store (iPhone) — or open your phone's internet icon (Chrome or Safari) and go to gemini.google.com.",
                "Tap the small \"+\" plus sign or picture icon next to the typing box, then choose \"Gallery\" or \"Photos\" and pick a clear picture from your phone.",
                "Tap inside the typing box, press and hold your finger for 1 second, tap \"Paste\" (using any sentence copied from here), or simply type what you want in plain English.",
                "Tap the Send arrow. Want a small fix after? Just reply: \"Keep the person's exact face, just change the shirt to bright royal blue.\""
            ),
            kidTip = "Always write \"keep the person's exact face\" so the app remembers not to change how you or your loved one looks!",
            starterPrompt = "Keep my face and smile exactly the same. Place me in a sunny outdoor garden café with soft warm morning sunlight, wearing a crisp cream linen shirt, shallow depth of field, realistic DSLR photo."
        ),
        AiToolTutorial(
            id = "chatgpt",
            toolName = "ChatGPT",
            nickname = "The Step-by-Step Photo Fixer",
            badge = "Best for Fixing One Spot",
            whereToFind = "Free app on Play Store / App Store (search \"ChatGPT\") or chatgpt.com",
            costNote = "Free daily image edits included",
            eli5Analogy = "Think of it like building with blocks, one piece at a time. First you say \"put a birthday cake on the table\", then you say \"light the candles\" — one short message at a time.",
            bestFor = "Changing messy rooms into clean studios, putting clear words on posters, and fixing only one small spot you circle with your finger.",
            steps = listOf(
                "Open the free \"ChatGPT\" app from your Play Store or App Store (or go to chatgpt.com on your phone's internet app).",
                "Tap the \"+\" plus sign or paperclip button next to the typing box, choose \"Photos\", and pick the picture you want to edit.",
                "Ask for ONE clear change first, like \"Change the messy room behind me into a bright, clean living room\", then tap Send.",
                "If one small spot still looks funny, tap on the finished picture, use your finger to paint over just that spot, and type what should go there instead. Tap the down-arrow to save!"
            ),
            kidTip = "Don't ask for 10 changes in one long message! Ask for one change at a time, check the picture, then ask for the next small tweak.",
            starterPrompt = "Edit this photo while keeping the person's exact face, hair, and outfit unchanged. Replace the background with a clean modern office with soft window daylight and warm indoor plants slightly blurred behind."
        ),
        AiToolTutorial(
            id = "midjourney",
            toolName = "Midjourney",
            nickname = "The Movie-Poster Painter",
            badge = "Best for Magazine-Style Art",
            whereToFind = "Open your phone's internet app (Chrome or Safari) and visit midjourney.com",
            costNote = "Paid website (great once you want luxury studio visuals)",
            eli5Analogy = "Midjourney is like a famous movie-poster artist who loves rich golden light and sharp colors. Even if you see short codes at the end of a sentence (like \"--ar 4:5\"), don't panic — that just means \"make it tall enough to fit a phone screen!\"",
            bestFor = "Eye-catching magazine covers, dramatic fashion portraits, storybook art, and luxury product adverts.",
            steps = listOf(
                "Open Chrome or Safari on your phone, visit midjourney.com, and sign in with your Google account.",
                "Tap the \"Create\" typing box at the top of the screen. You can also tap the little picture icon inside the box to attach a photo from your phone.",
                "Paste one of our ready-made sentences. Don't worry about the \"--ar 4:5\" code at the end — that simply tells the artist what shape of frame to draw (tall for Instagram/phones).",
                "Midjourney gives you 4 picture choices side-by-side! Tap the one you like best (labeled 1, 2, 3, or 4) to open it full-size, then tap the Save icon."
            ),
            kidTip = "Separate your ideas with commas like a short shopping list: \"happy baker, warm bakery, morning sunlight, tall phone shape --ar 4:5\".",
            starterPrompt = "Editorial portrait of a joyful young entrepreneur holding a fresh iced coffee outside a modern Lagos café, golden hour sunlight, crisp skin texture, 85mm lens, shallow depth of field --ar 4:5 --v 6.1"
        ),
        AiToolTutorial(
            id = "firefly",
            toolName = "Adobe Firefly",
            nickname = "The Magic Eraser & Clothes Swapper",
            badge = "Best for Erasing Strangers",
            whereToFind = "Open Chrome or Safari on your phone and go to firefly.adobe.com (free sign-in)",
            costNote = "Free starter credits every month",
            eli5Analogy = "Imagine having magic scissors and magic glue. You rub your finger over a stranger walking behind you or an old jacket in a photo, type what you want instead, and poof — it blends in naturally!",
            bestFor = "Removing strangers from the background, changing only someone's outfit, and widening a photo that was cut off too close.",
            steps = listOf(
                "Open Chrome or Safari on your phone and visit firefly.adobe.com, then tap \"Generative Fill\" (which just means \"Magic Brush Replace\").",
                "Tap \"Upload image\" (meaning: pick a photo from your phone's Gallery) and choose your picture.",
                "Use your finger like a highlighter pen to rub over ONLY the part you want removed or changed — like a messy wall, a stranger behind you, or your shirt.",
                "Type 3 simple words (like \"clean beige wall\" or \"navy suit jacket\"), tap Generate, pick your favorite of the 3 options, and tap Download to save!"
            ),
            kidTip = "Brush your finger slightly outside the edges of the object you want gone — that gives the magic eraser room to blend shadows smoothly.",
            starterPrompt = "Replace the selected background wall with clean warm beige plaster, soft natural window shadow falling gently from the left, photorealistic indoor lighting matching subject."
        ),
        AiToolTutorial(
            id = "ideogram_flux",
            toolName = "Ideogram & Flux",
            nickname = "The Spelling Whiz & Real Camera",
            badge = "Best for Signs & Real Words",
            whereToFind = "Open Chrome or Safari on your phone and visit ideogram.ai",
            costNote = "Free daily pictures with Google sign-in",
            eli5Analogy = "Many AI apps spell words backwards or funny like \"COFFFE\", but Ideogram wins the spelling bee! It writes clean words on shop signs, flyers, and T-shirts while keeping people looking real.",
            bestFor = "Shopfront signs, event flyers, T-shirts with real words, and natural-looking human skin without a fake plastic shine.",
            steps = listOf(
                "Open Chrome or Safari on your phone, visit ideogram.ai, and sign in quickly with Google.",
                "Whenever you want real text printed inside the picture, put those exact words inside quotation marks like \"OPEN DAILY\".",
                "Add a few plain words after it to describe the look, such as \"bright shop flyer\" or \"real street photo\".",
                "Tap Generate, save your favorite picture to your phone, and use OvaAI Studio afterward to give all your business photos the exact same color finish!"
            ),
            kidTip = "Keep words inside quotation marks short — 1 to 4 words like \"FRESH BREAD\" or \"SALE TODAY\" always spell cleaner than a long paragraph!",
            starterPrompt = "A cozy sunlit boutique storefront window with neat gold lettering that reads \"SILAB STUDIO\" painted on the glass, warm reflections of palm trees outside, shot on 35mm film camera, natural tones."
        )
    )

    val editingPrompts: List<ImageEditPrompt> = listOf(
        // 1-5: PEOPLE & SELFIES
        ImageEditPrompt(
            id = "p01",
            title = "Warm Sunset Window Glow",
            category = PromptCategory.PORTRAITS,
            eli5Summary = "Adds warm late-afternoon sunshine on your face while keeping you looking 100% like yourself.",
            recommendedTool = "Google Gemini or ChatGPT",
            promptText = "Keep the person's exact face, expression, skin tone, and hairstyle completely unchanged. Add warm golden-hour sunlight coming from a side window, soft natural catchlights in the eyes, gentle film grain, realistic DSLR 85mm f/1.8 photography."
        ),
        ImageEditPrompt(
            id = "p02",
            title = "Clean Work & CV Profile Photo",
            category = PromptCategory.PORTRAITS,
            eli5Summary = "Turns a casual phone selfie into a neat, trustworthy office or job-application photo.",
            recommendedTool = "ChatGPT or Google Gemini",
            promptText = "Transform this portrait into a crisp corporate headshot while preserving the exact facial features and identity. Change outfit to a well-tailored dark navy blazer over a crisp white shirt. Replace background with a softly blurred modern neutral gray studio backdrop, balanced softbox lighting."
        ),
        ImageEditPrompt(
            id = "p03",
            title = "Tidy Hair & Natural Skin Fix",
            category = PromptCategory.PORTRAITS,
            eli5Summary = "Cleans up loose flyaway hairs and oily shine while keeping your real skin looking natural.",
            recommendedTool = "Adobe Firefly or Google Gemini",
            promptText = "Retouch gently as a professional beauty photographer: remove messy flyaway hairs around the head, reduce harsh forehead oil shine, soften under-eye shadows slightly, and preserve 100% natural skin pores, freckles, and authentic expression."
        ),
        ImageEditPrompt(
            id = "p04",
            title = "Party & Owambe Spotlight",
            category = PromptCategory.PORTRAITS,
            eli5Summary = "Makes party outfits, lace, and beads sparkle with warm evening lights softly glowing behind you.",
            recommendedTool = "Google Gemini or Ideogram",
            promptText = "Enhance this celebration portrait while keeping faces and traditional attire intact. Deepen fabric colors and bead highlights, add a warm bokeh backdrop of soft golden fairy lights in the distance, balanced flash fill so skin glows naturally without blowing out highlights."
        ),
        ImageEditPrompt(
            id = "p05",
            title = "Classic Black & White Portrait",
            category = PromptCategory.PORTRAITS,
            eli5Summary = "Turns any portrait into a timeless black-and-white magazine photo with crisp contrast.",
            recommendedTool = "Any AI App (Gemini / ChatGPT)",
            promptText = "Convert into a timeless monochrome editorial portrait inspired by classic medium-format film. Preserve facial identity, sculpt gentle contrast along cheekbones, keep rich deep blacks and creamy highlights without losing eye detail."
        ),

        // 6-10: CHANGE BACKGROUND
        ImageEditPrompt(
            id = "p06",
            title = "Clean Plain Photo Studio Wall",
            category = PromptCategory.BACKGROUNDS,
            eli5Summary = "Erases a messy room behind you and drops in a smooth, tidy off-white studio wall with real ground shadows.",
            recommendedTool = "Adobe Firefly or ChatGPT",
            promptText = "Keep the main subject, clothing, and pose untouched. Replace the entire background with a seamless warm off-white cyclorama photo studio wall, preserving realistic soft contact shadows under feet and subtle wrap-around light on edges."
        ),
        ImageEditPrompt(
            id = "p07",
            title = "Sunny Rooftop Café Sunset",
            category = PromptCategory.BACKGROUNDS,
            eli5Summary = "Places your photo at a cozy rooftop café with warm sunset light and blurred city views behind you.",
            recommendedTool = "Google Gemini or ChatGPT",
            promptText = "Place the subject naturally at an outdoor rooftop café at sunset without altering their face or body proportions. Warm amber skyline bokeh, wooden café table edge, green potted palms in the background, matching sunset rim light along hair and shoulders."
        ),
        ImageEditPrompt(
            id = "p08",
            title = "Erase Strangers & Street Clutter",
            category = PromptCategory.BACKGROUNDS,
            eli5Summary = "Wipes away random people walking behind you, power lines, and trash bins so only you remain.",
            recommendedTool = "Adobe Firefly or Google Gemini",
            promptText = "Remove all background bystanders, parked cars, overhead wires, and floor clutter from this photo. Seamlessly reconstruct the natural pavement, greenery, and architecture behind them so the main subject stands alone cleanly."
        ),
        ImageEditPrompt(
            id = "p09",
            title = "Zoom Out & Show More Room",
            category = PromptCategory.BACKGROUNDS,
            eli5Summary = "Widens a photo that was zoomed in too tight so it fits tall phone screens or wide posters.",
            recommendedTool = "Adobe Firefly or Midjourney",
            promptText = "Outpaint and extend all four sides of this image outward to a 4:5 vertical frame, naturally continuing the existing floor texture, architectural lines, sky gradient, and warm daylight direction without distorting the central subject."
        ),
        ImageEditPrompt(
            id = "p10",
            title = "Rainy City Night Lights",
            category = PromptCategory.BACKGROUNDS,
            eli5Summary = "Puts colorful evening city lights and shiny wet streets behind the person at night.",
            recommendedTool = "Google Gemini or Ideogram",
            promptText = "Keep the subject's identity and pose identical. Swap the setting to an atmospheric city street right after light rain at night, glowing blue and amber reflections on dark wet asphalt, soft neon bokeh far behind, realistic cool-warm night rim light on jacket."
        ),

        // 11-15: SHOP & BUSINESS
        ImageEditPrompt(
            id = "p11",
            title = "Luxury Stone Table Product Shot",
            category = PromptCategory.BUSINESS,
            eli5Summary = "Places your bottle, shoe, cream, or snack on a clean stone table like a glossy shop advert.",
            recommendedTool = "Adobe Firefly or ChatGPT",
            promptText = "Keep the product label, logo text, shape, and packaging 100% accurate and legible. Place it resting on a matte travertine marble pedestal beside soft sunlight shadows from a botanical leaf, neutral cream studio backdrop, crisp commercial photography."
        ),
        ImageEditPrompt(
            id = "p12",
            title = "Boutique Clothes Hanger Shot",
            category = PromptCategory.BUSINESS,
            eli5Summary = "Shows your dress, shirt, or outfit neatly hung in a bright boutique setting ready to post.",
            recommendedTool = "Google Gemini or ChatGPT",
            promptText = "Preserve the exact fabric pattern, stitching, and garment colors of this clothing item. Present it styled cleanly on a minimalist wooden hanger against a sunlit textured linen wall with natural soft shadows, boutique e-commerce catalog look."
        ),
        ImageEditPrompt(
            id = "p13",
            title = "Fresh & Delicious Food Menu Photo",
            category = PromptCategory.BUSINESS,
            eli5Summary = "Makes homemade food photos look bright, warm, and appetizing while keeping the real dish honest.",
            recommendedTool = "Google Gemini or ChatGPT",
            promptText = "Enhance this food photo for a restaurant menu while keeping the real dish authentic. Add crisp appetizing warm daylight from behind, gentle wisps of fresh steam, clean ceramic plate edges, remove stray crumbs on the table, 45-degree dining angle."
        ),
        ImageEditPrompt(
            id = "p14",
            title = "Clean Wooden Desk Gadget Shot",
            category = PromptCategory.BUSINESS,
            eli5Summary = "Drops your phone case, watch, book, or product onto a neat wooden desk in soft morning light.",
            recommendedTool = "Adobe Firefly or Google Gemini",
            promptText = "Place this item cleanly on a matte walnut wood desk next to a subtle ceramic mug and soft morning window blinds shadow, clean modern tech lifestyle aesthetic, crisp focus on the product, creamy blurred office background."
        ),
        ImageEditPrompt(
            id = "p15",
            title = "Pure White Online-Shop Cutout",
            category = PromptCategory.BUSINESS,
            eli5Summary = "Puts your product on a clean pure-white background for online stores with one soft shadow underneath.",
            recommendedTool = "ChatGPT or Adobe Firefly",
            promptText = "Isolate the exact product cleanly onto a pure #FFFFFF white marketplace background. Keep every label, zipper, and texture unchanged, remove hands or table clutter, and add only a soft, natural contact shadow directly beneath the base."
        ),

        // 16-20: FIX OLD PHOTOS
        ImageEditPrompt(
            id = "p16",
            title = "Rescue Torn or Folded Old Photos",
            category = PromptCategory.RESTORE,
            eli5Summary = "Erases fold lines, white scratches, and dust spots on old printed family pictures.",
            recommendedTool = "Google Gemini or ChatGPT",
            promptText = "Carefully restore this vintage photograph: heal creases, white scratches, dust specks, and torn corners while strictly preserving the exact faces, eyes, and original period clothing details. Keep gentle authentic warmth rather than over-smoothing."
        ),
        ImageEditPrompt(
            id = "p17",
            title = "Add Natural Color to Old Black & White",
            category = PromptCategory.RESTORE,
            eli5Summary = "Brings believable, gentle real-life colors back to grandparents' black-and-white snapshots.",
            recommendedTool = "ChatGPT or Google Gemini",
            promptText = "Colorize this black-and-white historical photo with historically accurate, understated natural colors — true-to-life skin undertones, muted vintage fabrics, soft foliage greens, and natural sky blue — keeping original grain and facial expressions untouched."
        ),
        ImageEditPrompt(
            id = "p18",
            title = "Brighten Dark Faces Against Sunny Windows",
            category = PromptCategory.RESTORE,
            eli5Summary = "Lights up faces that came out too dark because a bright window or sunny sky was behind them.",
            recommendedTool = "Google Gemini or ChatGPT",
            promptText = "Lift shadow detail naturally on the person's dark face and outfit as if a soft bounce reflector were held in front of them, while keeping the bright outdoor sky behind them rich and unclipped. Maintain authentic contrast and natural colors."
        ),
        ImageEditPrompt(
            id = "p19",
            title = "Clear Up Slightly Blurry Handshake",
            category = PromptCategory.RESTORE,
            eli5Summary = "Clears up mild camera shake and fuzziness so eyes, smiles, and shirt patterns look sharp again.",
            recommendedTool = "ChatGPT or Ideogram",
            promptText = "Gently deblur and sharpen fine details across eyes, hair, and fabric patterns to recover from slight handheld camera shake. Avoid artificial halos, heavy sharpening lines, or altering the person's natural facial geometry."
        ),
        ImageEditPrompt(
            id = "p20",
            title = "Remove White Glare on Eyeglasses",
            category = PromptCategory.RESTORE,
            eli5Summary = "Wipes away bright phone or window reflections on eyeglasses so the person's eyes show clearly.",
            recommendedTool = "Adobe Firefly or Google Gemini",
            promptText = "Remove the harsh bright reflections and glare from the eyeglass lenses while preserving the exact eye shape, iris color, eyelashes, and frame style clearly visible behind natural subtle glass transparency."
        ),

        // 21-24: FUN & ART
        ImageEditPrompt(
            id = "p21",
            title = "Cute 3D Miniature Toy Figure",
            category = PromptCategory.CREATIVE,
            eli5Summary = "Turns a photo of a person or pet into a cute mini collectible toy standing on a wooden base.",
            recommendedTool = "ChatGPT or Midjourney",
            promptText = "Reimagine the subject as a charming stylized 3D collectible figurine with smooth matte vinyl texture, recognizable hairstyle, glasses, and outfit colors, standing on a round wooden display base in soft studio lighting, macro toy photography."
        ),
        ImageEditPrompt(
            id = "p22",
            title = "Cozy Children's Book Painting",
            category = PromptCategory.CREATIVE,
            eli5Summary = "Repaints your favorite photo like a warm hand-painted watercolor picture book page.",
            recommendedTool = "Midjourney or ChatGPT",
            promptText = "Repaint this scene as a warm hand-painted watercolor and ink storybook illustration on cold-press cotton paper, preserving the likeness and pose, featuring gentle brush washes, sunlit paper highlights, and charming cozy atmosphere."
        ),
        ImageEditPrompt(
            id = "p23",
            title = "Change Trees to Golden Autumn Leaves",
            category = PromptCategory.CREATIVE,
            eli5Summary = "Swaps green outdoor trees and grass into warm amber autumn leaves and soft golden light.",
            recommendedTool = "Google Gemini or Adobe Firefly",
            promptText = "Transform the trees and ground around the subject into warm autumn foliage with amber and copper fallen leaves, soft crisp afternoon sky light, keeping the central path and person completely unchanged in natural scale."
        ),
        ImageEditPrompt(
            id = "p24",
            title = "Warm 1990s Camera Film Look",
            category = PromptCategory.CREATIVE,
            eli5Summary = "Gives modern phone snapshots nostalgic 1990s printed-photo warmth and soft colors.",
            recommendedTool = "Google Gemini or ChatGPT",
            promptText = "Restyle the lighting and color grade to look like an authentic 1990s 35mm consumer film snapshot — slightly warm highlights, subtle green-tinted shadows, gentle organic film grain, soft lens halation, keeping subjects 100% unaltered."
        )
    )

    val videoToolTutorials: List<AiToolTutorial> = listOf(
        AiToolTutorial(
            id = "veo",
            toolName = "Google Veo (Flow / Gemini)",
            nickname = "The Smooth Short-Clip Maker",
            badge = "Best First Video AI",
            whereToFind = "Open the Google Gemini app or visit labs.google/fx/tools/flow in Chrome/Safari",
            costNote = "Included in select Google AI plans (free previews available on some accounts)",
            eli5Analogy = "Think of it like giving a friendly movie cameraman a short note — you describe who is in the scene, what moves gently, and what kind of light you want, and it films a short smooth video clip for you.",
            bestFor = "Realistic product clips, golden-hour outdoor shots, calm talking/lifestyle scenes, and bringing a still photo to life.",
            steps = listOf(
                "Open Google Gemini or Flow in your phone's browser and sign in with your Google account.",
                "Choose the Video option (or tap the video camera icon if shown in your plan).",
                "Type one short sentence describing the subject, one simple movement, and the lighting — or attach a clear photo you want animated.",
                "Wait about a minute for your clip to finish, tap Save to download the MP4 to your phone, then bring it into OvaAI Studio to color-match it with your photos!"
            ),
            kidTip = "Ask for ONE gentle camera move (like \"slow camera zoom in\") instead of lots of fast action so your clip looks smooth and natural.",
            starterPrompt = "Close-up sunlit video of steam gently rising from a ceramic mug of fresh coffee on a wooden café table, soft morning window light, slow smooth push-in camera move, realistic handheld film look, no text."
        ),
        AiToolTutorial(
            id = "sora",
            toolName = "OpenAI Sora",
            nickname = "The Imagination Movie Maker",
            badge = "Best for Story Scenes",
            whereToFind = "Visit sora.com in Chrome or Safari and sign in with your ChatGPT account",
            costNote = "Requires eligible ChatGPT Plus/Pro account (check current availability)",
            eli5Analogy = "Sora is like a mini film studio inside your browser. You tell it the mood, weather, and story beat in plain words, and it builds a clean moving clip you can download straight to your Gallery.",
            bestFor = "Creative brand intros, cozy weather backgrounds, dreamy slow-motion clips, and short visual stories.",
            steps = listOf(
                "Open Chrome or Safari, go to sora.com, and sign in with your ChatGPT account.",
                "Tap the Create box at the bottom of the screen and choose portrait (vertical) for WhatsApp Status/Reels or landscape for YouTube.",
                "Paste one of our ready-made video sentences below — keep it clear and calm for best results.",
                "Tap Generate, preview your video clip, save the MP4, and finish its color look inside OvaAI Studio."
            ),
            kidTip = "Vertical clips (9:16) fill a phone screen nicely for Status, TikTok, and Instagram Reels — pick portrait shape before generating!",
            starterPrompt = "Vertical 9:16 slow-motion shot of warm golden rain falling outside a cozy bakery window at dusk, glowing amber lights inside, calm cinematic atmosphere, natural motion, smooth lens focus."
        ),
        AiToolTutorial(
            id = "runway",
            toolName = "Runway",
            nickname = "The Photo-to-Video Animator",
            badge = "Best for Animating Photos",
            whereToFind = "Visit runwayml.com in your browser or search \"Runway\" on Play Store / App Store",
            costNote = "Free starter credits to test short clips",
            eli5Analogy = "Imagine taking a printed photograph and gently pressing Play. Runway lets clouds drift, smiles brighten, dresses sway slightly in the breeze, and water sparkle without changing the picture's style.",
            bestFor = "Animating product photos, turning event flyers into moving clips, and gentle breeze/water motion.",
            steps = listOf(
                "Sign up free on runwayml.com or open the Runway app on your phone.",
                "Tap Image to Video and upload one sharp, well-lit picture from your Gallery.",
                "Write a short sentence describing only what should move (for example: \"gentle breeze moves hair and leaves, camera slowly glides forward\").",
                "Export the MP4 to your phone, then add it beside your matching photos in OvaAI Studio so they share the exact same color finish!"
            ),
            kidTip = "Because Runway already sees your photo, you don't need to re-describe everything in the photo — just describe the movement!",
            starterPrompt = "Subtle gentle breeze moves the fabric and green leaves in the background while sunlight softly shimmers. Very slow smooth camera push-in, keeping the subject natural and steady."
        ),
        AiToolTutorial(
            id = "capcut",
            toolName = "CapCut AI",
            nickname = "The Easy Phone Clip Editor",
            badge = "Easiest Everyday App",
            whereToFind = "Free app on Play Store / App Store (search \"CapCut\")",
            costNote = "Free core editing tools included",
            eli5Analogy = "CapCut is like simple scissors and glue for phone videos. Use it to trim pauses, add clear captions, or join two short clips together, then bring the clip into OvaAI to match your photos and mute noisy background sound.",
            bestFor = "Joining short clips, adding automatic subtitles, and quick social video touch-ups on your phone.",
            steps = listOf(
                "Open CapCut and tap New project, then pick your video clips from your phone Gallery.",
                "Trim the messy start or end by dragging the white handles left or right.",
                "Tap Text → Auto captions if you want words on screen so people can watch with sound turned off.",
                "Export as MP4, then batch-filter and optionally mute background noise right inside OvaAI Studio!"
            ),
            kidTip = "When exporting from CapCut, choose 1080p so your clip looks sharp on WhatsApp without making the file too huge.",
            starterPrompt = "Checklist before posting: 1) Trim awkward 1-second pause at the start. 2) Keep the clip under 20 seconds for Status/Reels. 3) Run it through OvaAI Studio with your matching photo filter (and mute wind noise if needed)."
        )
    )

    val videoPrompts: List<VideoEditPrompt> = listOf(
        VideoEditPrompt(
            id = "v1",
            title = "Glowing Product Turntable Clip",
            category = VideoPromptCategory.BUSINESS,
            eli5Summary = "Makes a shop product look like it was filmed in a bright luxury studio slowly rotating on a stand.",
            recommendedTool = "Google Veo or Runway",
            promptText = "Smooth slow circular camera orbit around the product resting on a clean matte stone pedestal, warm soft window light glinting off the surface, shallow depth of field, luxury commercial product video, 4 seconds, no text."
        ),
        VideoEditPrompt(
            id = "v2",
            title = "Fresh Food Steam & Golden Light",
            category = VideoPromptCategory.BUSINESS,
            eli5Summary = "Brings restaurant or catering photos to life with gentle steam and appetizing warm sunlight.",
            recommendedTool = "Google Veo or Sora",
            promptText = "Close-up appetizing shot of warm steam rising gently from a freshly plated meal on a rustic wooden table, soft golden afternoon sunlight pouring from the side, very slow smooth push-in camera move, natural realistic texture."
        ),
        VideoEditPrompt(
            id = "v3",
            title = "Gentle Breeze Photo Animation",
            category = VideoPromptCategory.PHOTO_TO_VIDEO,
            eli5Summary = "Turns a still outdoor portrait into a calm living photo where hair, clothes, and leaves move softly.",
            recommendedTool = "Runway or Google Veo",
            promptText = "Keep the person's face and pose natural and steady. Add a gentle warm breeze subtly moving the leaves and fabric edges, soft golden sunlight flickering naturally, very slow subtle camera drift forward."
        ),
        VideoEditPrompt(
            id = "v4",
            title = "Sparkling Water & Drifting Clouds",
            category = VideoPromptCategory.PHOTO_TO_VIDEO,
            eli5Summary = "Animates beach, lake, or outdoor travel pictures with peaceful waves and slow moving sky clouds.",
            recommendedTool = "Runway or Sora",
            promptText = "Peaceful gentle ripples shimmer across the water while soft white clouds drift slowly across the sky. Keep the shoreline and foreground completely stable, calm natural daylight motion, steady tripod view."
        ),
        VideoEditPrompt(
            id = "v5",
            title = "Cozy Café Background Loop",
            category = VideoPromptCategory.SOCIAL,
            eli5Summary = "Creates a relaxing vertical video backdrop ideal for WhatsApp Status quotes or announcements.",
            recommendedTool = "OpenAI Sora or Google Veo",
            promptText = "Vertical 9:16 calm morning view beside a sunlit café window with potted plants gently swaying, soft warm bokeh lights glowing in the background, plenty of clean space in the center for text overlay, smooth natural loop."
        ),
        VideoEditPrompt(
            id = "v6",
            title = "Clean Tech / Studio Desk Reveal",
            category = VideoPromptCategory.SOCIAL,
            eli5Summary = "A neat, bright desk pan shot perfect for introducing a new tip, service, or business update.",
            recommendedTool = "Google Veo or Sora",
            promptText = "Slow smooth horizontal camera glide across a tidy minimalist wooden desk with a closed notebook, ceramic cup, and warm sunlight casting soft window shadows, crisp clean tones, modern editorial video look."
        ),
        VideoEditPrompt(
            id = "v7",
            title = "Warm Evening Streetlights Glow",
            category = VideoPromptCategory.STORY,
            eli5Summary = "Gives a cozy movie-style twilight scene with soft glowing lights and gentle passing breeze.",
            recommendedTool = "OpenAI Sora or Runway",
            promptText = "Cinematic twilight street scene with warm amber streetlights reflecting softly on damp pavement after light rain, gentle calm atmosphere, slow steady forward dolly movement, natural rich shadows."
        ),
        VideoEditPrompt(
            id = "v8",
            title = "Paper & Gold Ribbon Celebration",
            category = VideoPromptCategory.STORY,
            eli5Summary = "Festive slow-motion confetti drift perfect for birthdays, launches, and thank-you posts.",
            recommendedTool = "OpenAI Sora or Google Veo",
            promptText = "Vertical 9:16 slow-motion shot of delicate gold and cream paper confetti gently floating down against a soft warm navy backdrop, subtle glowing rim light, joyful elegant celebration intro clip."
        )
    )
}

