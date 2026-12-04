package com.example.model

data class AiToolTutorial(
    val id: String,
    val toolName: String,
    val nickname: String,
    val badge: String,
    val eli5Analogy: String,
    val bestFor: String,
    val steps: List<String>,
    val kidTip: String,
    val starterPrompt: String
)

enum class PromptCategory(val label: String) {
    ALL("All (24)"),
    PORTRAITS("Portraits & Glow"),
    BACKGROUNDS("Background Swap"),
    BUSINESS("Product & Biz"),
    RESTORE("Fix & Restore"),
    CREATIVE("Creative & Fun")
}

data class ImageEditPrompt(
    val id: String,
    val title: String,
    val category: PromptCategory,
    val eli5Summary: String,
    val recommendedTool: String,
    val promptText: String
)

object AiTutorialsCatalog {

    val toolTutorials: List<AiToolTutorial> = listOf(
        AiToolTutorial(
            id = "gemini",
            toolName = "Google Gemini (Imagen 3)",
            nickname = "The Friendly Picture Genie",
            badge = "Best for Simple Chat",
            eli5Analogy = "Imagine talking to a super-smart painter friend on your phone. You tell them in plain words what you want, and if you want to change the hat color after, you just ask!",
            bestFor = "Natural-looking photos, African fashion shoots, clean flyers, and quick back-and-forth changes.",
            steps = listOf(
                "Open Gemini on your phone or browser and tap the little '+' or picture button.",
                "Pick a clear photo from your gallery (or start with an empty chat to draw something brand new).",
                "Tell it who is in the picture, what they are doing, and what kind of light is shining on them — just like telling a story.",
                "Want a fix? Simply reply: 'Keep the face the same, just change the shirt to bright royal blue.'"
            ),
            kidTip = "Always say 'keep the person's exact face' so the genie doesn't accidentally draw a stranger!",
            starterPrompt = "Keep my face and smile exactly the same. Place me in a sunny outdoor garden café with soft warm morning sunlight, wearing a crisp cream linen shirt, shallow depth of field, realistic DSLR photo."
        ),
        AiToolTutorial(
            id = "chatgpt",
            toolName = "ChatGPT (GPT Image / DALL·E)",
            nickname = "The Story-Drawing Robot",
            badge = "Best for Step-by-Step Edits",
            eli5Analogy = "Think of it like building with LEGO bricks. You place one brick first ('put a cake on the table'), then add another brick ('make the candles glow'), one chat message at a time.",
            bestFor = "Editing specific parts of a photo, putting clear words on posters, and turning rough sketches into polished scenes.",
            steps = listOf(
                "Tap the paperclip or photo icon in ChatGPT and upload your picture.",
                "Describe ONE big change first in simple words, like 'Change the messy room behind me into a clean white photo studio.'",
                "Look at the result. If something small looks silly, tap the image and paint over that spot with your finger to fix only that piece.",
                "Ask for brighter colors or softer shadows until you smile at the result, then save it."
            ),
            kidTip = "Don't ask for 10 things at once! Give one or two easy instructions, then polish in the next message.",
            starterPrompt = "Edit this photo while keeping the person's exact face, hair, and outfit unchanged. Replace the background with a clean modern office with soft window daylight and warm indoor plants slightly blurred behind."
        ),
        AiToolTutorial(
            id = "midjourney",
            toolName = "Midjourney",
            nickname = "The Master Art Painter",
            badge = "Best for Movie-Poster Quality",
            eli5Analogy = "Midjourney is like a famous movie artist who loves magical lighting and rich colors. You give it magic recipe words at the end (like '--ar 4:5') to pick the frame shape!",
            bestFor = "Ultra-sharp magazine covers, dreamy fashion portraits, dramatic lighting, and luxury product scenes.",
            steps = listOf(
                "Type your idea starting with WHO/WHAT is in the picture, then WHERE they are, then WHAT LIGHT hits them.",
                "Add a photo link or upload your picture as a 'Character Reference' (--cref) so it copies the look.",
                "Pick your picture shape at the end: '--ar 4:5' for Instagram, '--ar 16:9' for YouTube, or '--ar 1:1' for a square.",
                "Midjourney gives you 4 small drawings. Pick your favorite (U1 to U4) to make it big and crisp!"
            ),
            kidTip = "Keep prompts short like a grocery list separated by commas: 'happy baker, warm bakery, golden sunlight, 50mm lens --ar 4:5'.",
            starterPrompt = "Editorial portrait of a joyful young entrepreneur holding a fresh iced coffee outside a modern Lagos café, golden hour sunlight, crisp skin texture, 85mm lens, shallow depth of field --ar 4:5 --v 6.1"
        ),
        AiToolTutorial(
            id = "firefly",
            toolName = "Adobe Firefly",
            nickname = "The Magic Eraser & Sticker Box",
            badge = "Best for Swapping Clothes & Spots",
            eli5Analogy = "Imagine having magic scissors and magic glue. You rub your finger over a trash can or old jacket in a photo, type what you want instead, and poof — it blends right in!",
            bestFor = "Removing photobombers, changing only someone's outfit, expanding cropped photos wider, and safe commercial business ads.",
            steps = listOf(
                "Open Adobe Firefly and choose 'Generative Fill' (the magic paintbrush tool).",
                "Swipe your finger over the ONLY part you want to change — like an old wall, a photobomber, or your shirt.",
                "Type 3 to 5 simple words describing what should go in that brushed spot, like 'dark navy tailored blazer'.",
                "Tap Generate and flip through the 3 choices until the shadows match your original photo!"
            ),
            kidTip = "Brush slightly OUTSIDE the edges of the object you are swapping so the magic glue blends smoothly with the shadows.",
            starterPrompt = "Replace the selected background wall with clean warm beige plaster, soft natural window shadow falling gently from the left, photorealistic indoor lighting matching subject."
        ),
        AiToolTutorial(
            id = "ideogram_flux",
            toolName = "Ideogram & Flux",
            nickname = "The Spelling Whiz & Real Camera",
            badge = "Best for Signs, Logos & Realism",
            eli5Analogy = "Some AI robots spell words funny like 'COFFFE', but Ideogram is top of the spelling bee! And Flux looks so much like a real camera photo you can count every eyelash.",
            bestFor = "T-shirts, neon signs, shopfront banners with real words, plus super-realistic natural human skin without plastic shine.",
            steps = listOf(
                "When you want real words inside an image, put those exact words inside quote marks like \"OPEN DAILY\".",
                "Write the style right after: 'clean flat flyer', 'realistic street photo', or '3D wooden sign'.",
                "Turn on 'Magic Prompt' (if using Ideogram) if you want the robot to add helpful lighting words for you.",
                "Run your finished picture through OvaAI afterward to give your whole batch the exact same color finish!"
            ),
            kidTip = "Keep quoted text short — 1 to 4 words like \"OVA AI\" or \"FRESH BAKED\" spells way cleaner than a whole paragraph!",
            starterPrompt = "A cozy sunlit boutique storefront window with neat gold lettering that reads \"SILAB STUDIO\" painted on the glass, warm reflections of palm trees outside, shot on 35mm film camera, natural tones."
        )
    )

    val editingPrompts: List<ImageEditPrompt> = listOf(
        // 1-5: PORTRAITS & GLOW
        ImageEditPrompt(
            id = "p01",
            title = "Golden Hour Window Glow",
            category = PromptCategory.PORTRAITS,
            eli5Summary = "Adds warm late-afternoon sunshine on your face while keeping you looking 100% like yourself.",
            recommendedTool = "Gemini / ChatGPT",
            promptText = "Keep the person's exact face, expression, skin tone, and hairstyle completely unchanged. Add warm golden-hour sunlight coming from a side window, soft natural catchlights in the eyes, gentle film grain, realistic DSLR 85mm f/1.8 photography."
        ),
        ImageEditPrompt(
            id = "p02",
            title = "LinkedIn Executive Headshot",
            category = PromptCategory.PORTRAITS,
            eli5Summary = "Turns a casual phone selfie into a clean, trustworthy office profile photo.",
            recommendedTool = "ChatGPT / Gemini",
            promptText = "Transform this portrait into a crisp corporate headshot while preserving the exact facial features and identity. Change outfit to a well-tailored dark navy blazer over a crisp white shirt. Replace background with a softly blurred modern neutral gray studio backdrop, balanced softbox lighting."
        ),
        ImageEditPrompt(
            id = "p03",
            title = "Natural Skin & Stray Hair Tidy",
            category = PromptCategory.PORTRAITS,
            eli5Summary = "Cleans up flyaway hairs and harsh shine while keeping natural skin texture real (no plastic look!).",
            recommendedTool = "Adobe Firefly / Gemini",
            promptText = "Retouch gently as a professional beauty photographer: remove messy flyaway hairs around the head, reduce harsh forehead oil shine, soften under-eye shadows slightly, and preserve 100% natural skin pores, freckles, and authentic expression."
        ),
        ImageEditPrompt(
            id = "p04",
            title = "Owambe Celebration Spotlight",
            category = PromptCategory.PORTRAITS,
            eli5Summary = "Makes party outfits and traditional beads sparkle with rich evening lighting.",
            recommendedTool = "Gemini / Flux",
            promptText = "Enhance this celebration portrait while keeping faces and traditional attire intact. Deepen fabric colors and bead highlights, add a warm bokeh backdrop of soft golden fairy lights in the distance, balanced flash fill so skin glows naturally without blowing out highlights."
        ),
        ImageEditPrompt(
            id = "p05",
            title = "Classic Black & White Magazine",
            category = PromptCategory.PORTRAITS,
            eli5Summary = "Turns any portrait into a timeless black-and-white hero shot with strong contrast.",
            recommendedTool = "Any AI Editor",
            promptText = "Convert into a timeless monochrome editorial portrait inspired by classic medium-format film. Preserve facial identity, sculpt gentle contrast along cheekbones, keep rich deep blacks and creamy highlights without losing eye detail."
        ),

        // 6-10: BACKGROUND SWAP
        ImageEditPrompt(
            id = "p06",
            title = "Clean Minimal Photo Studio",
            category = PromptCategory.BACKGROUNDS,
            eli5Summary = "Erases a busy room behind you and drops in a smooth, tidy studio wall with real ground shadows.",
            recommendedTool = "Adobe Firefly / ChatGPT",
            promptText = "Keep the main subject, clothing, and pose untouched. Replace the entire background with a seamless warm off-white cyclorama photo studio wall, preserving realistic soft contact shadows under feet and subtle wrap-around light on edges."
        ),
        ImageEditPrompt(
            id = "p07",
            title = "Tropical Rooftop Café Sunset",
            category = PromptCategory.BACKGROUNDS,
            eli5Summary = "Moves your photo to a sunny rooftop cafe with city lights warming up behind you.",
            recommendedTool = "Gemini / ChatGPT",
            promptText = "Place the subject naturally at an outdoor rooftop café at sunset without altering their face or body proportions. Warm amber skyline bokeh, wooden café table edge, green potted palms in the background, matching sunset rim light along hair and shoulders."
        ),
        ImageEditPrompt(
            id = "p08",
            title = "Remove Photobombers & Clutter",
            category = PromptCategory.BACKGROUNDS,
            eli5Summary = "Cleans out strangers, power lines, and trash bins so only you and the nice view remain.",
            recommendedTool = "Adobe Firefly / Gemini",
            promptText = "Remove all background bystanders, parked cars, overhead wires, and floor clutter from this photo. Seamlessly reconstruct the natural pavement, greenery, and architecture behind them so the main subject stands alone cleanly."
        ),
        ImageEditPrompt(
            id = "p09",
            title = "Uncrop & Expand Photo Edges",
            category = PromptCategory.BACKGROUNDS,
            eli5Summary = "Zooms the camera backward so a tight picture fits tall phone screens or wide banners.",
            recommendedTool = "Adobe Firefly / Midjourney",
            promptText = "Outpaint and extend all four sides of this image outward to a 4:5 vertical frame, naturally continuing the existing floor texture, architectural lines, sky gradient, and warm daylight direction without distorting the central subject."
        ),
        ImageEditPrompt(
            id = "p10",
            title = "Rainy City Night Neon",
            category = PromptCategory.BACKGROUNDS,
            eli5Summary = "Puts colorful city lights and shiny wet streets behind the person at night.",
            recommendedTool = "Flux / Gemini",
            promptText = "Keep the subject's identity and pose identical. Swap the setting to an atmospheric city street right after light rain at night, glowing blue and amber reflections on dark wet asphalt, soft neon bokeh far behind, realistic cool-warm night rim light on jacket."
        ),

        // 11-15: PRODUCT & BUSINESS
        ImageEditPrompt(
            id = "p11",
            title = "Luxury Marble Pedestal Product",
            category = PromptCategory.BUSINESS,
            eli5Summary = "Places your bottle, shoe, or snack on a clean stone table like a glossy magazine ad.",
            recommendedTool = "Firefly / ChatGPT",
            promptText = "Keep the product label, logo text, shape, and packaging 100% accurate and legible. Place it resting on a matte travertine marble pedestal beside soft sunlight shadows from a botanical leaf, neutral cream studio backdrop, crisp commercial photography."
        ),
        ImageEditPrompt(
            id = "p12",
            title = "Apparel Flat-Lay to Model",
            category = PromptCategory.BUSINESS,
            eli5Summary = "Shows your clothing item neatly styled in a bright boutique setting ready for Instagram.",
            recommendedTool = "Gemini / ChatGPT",
            promptText = "Preserve the exact fabric pattern, stitching, and garment colors of this clothing item. Present it styled cleanly on a minimalist wooden hanger against a sunlit textured linen wall with natural soft shadows, boutique e-commerce catalog look."
        ),
        ImageEditPrompt(
            id = "p13",
            title = "Mouthwatering Food Menu Pop",
            category = PromptCategory.BUSINESS,
            eli5Summary = "Makes homemade food photos look warm, steamy, and delicious without looking fake.",
            recommendedTool = "Gemini / ChatGPT",
            promptText = "Enhance this food photo for a restaurant menu while keeping the real dish authentic. Add crisp appetizing warm daylight from behind, gentle wisps of fresh steam, clean ceramic plate edges, remove stray crumbs on the table, 45-degree dining angle."
        ),
        ImageEditPrompt(
            id = "p14",
            title = "Minimalist Tech Desk Mockup",
            category = PromptCategory.BUSINESS,
            eli5Summary = "Drops your product or gadget onto a tidy modern creator desk with soft morning light.",
            recommendedTool = "Adobe Firefly / Flux",
            promptText = "Place this item cleanly on a matte walnut wood desk next to a subtle ceramic mug and soft morning window blinds shadow, clean modern tech lifestyle aesthetic, crisp focus on the product, creamy blurred office background."
        ),
        ImageEditPrompt(
            id = "p15",
            title = "Pure White E-Commerce Cutout",
            category = PromptCategory.BUSINESS,
            eli5Summary = "Puts your product on a clean pure-white background for online shops with one subtle shadow.",
            recommendedTool = "ChatGPT / Firefly",
            promptText = "Isolate the exact product cleanly onto a pure #FFFFFF white marketplace background. Keep every label, zipper, and texture unchanged, remove hands or table clutter, and add only a soft, natural contact shadow directly beneath the base."
        ),

        // 16-20: FIX & RESTORE
        ImageEditPrompt(
            id = "p16",
            title = "Old Family Photo Rescue",
            category = PromptCategory.RESTORE,
            eli5Summary = "Erases fold lines, dust spots, and tears on faded vintage family photos.",
            recommendedTool = "Gemini / ChatGPT",
            promptText = "Carefully restore this vintage photograph: heal creases, white scratches, dust specks, and torn corners while strictly preserving the exact faces, eyes, and original period clothing details. Keep gentle authentic warmth rather than over-smoothing."
        ),
        ImageEditPrompt(
            id = "p17",
            title = "Colorize Black & White Memory",
            category = PromptCategory.RESTORE,
            eli5Summary = "Brings natural, believable real-world colors back to grandparents' black-and-white snapshots.",
            recommendedTool = "ChatGPT / Gemini",
            promptText = "Colorize this black-and-white historical photo with historically accurate, understated natural colors — true-to-life skin undertones, muted vintage fabrics, soft foliage greens, and natural sky blue — keeping original grain and facial expressions untouched."
        ),
        ImageEditPrompt(
            id = "p18",
            title = "Fix Dark Backlit Silhouette",
            category = PromptCategory.RESTORE,
            eli5Summary = "Brightens faces when someone stood in front of a bright window or sunny sky.",
            recommendedTool = "Gemini / Lightroom AI",
            promptText = "Lift shadow detail naturally on the person's dark face and outfit as if a soft bounce reflector were held in front of them, while keeping the bright outdoor sky behind them rich and unclipped. Maintain authentic contrast and natural colors."
        ),
        ImageEditPrompt(
            id = "p19",
            title = "Sharpen Motion-Blurred Snapshot",
            category = PromptCategory.RESTORE,
            eli5Summary = "Clears up slight camera shake and fuzziness so eyes and text look crisp again.",
            recommendedTool = "Flux / ChatGPT",
            promptText = "Gently deblur and sharpen fine details across eyes, hair, and fabric patterns to recover from slight handheld camera shake. Avoid artificial halos, heavy sharpening lines, or altering the person's natural facial geometry."
        ),
        ImageEditPrompt(
            id = "p20",
            title = "Remove Glasses Glare",
            category = PromptCategory.RESTORE,
            eli5Summary = "Wipes away bright green or white screen reflections on eyeglasses so eyes shine clearly.",
            recommendedTool = "Adobe Firefly / Gemini",
            promptText = "Remove the harsh bright reflections and glare from the eyeglass lenses while preserving the exact eye shape, iris color, eyelashes, and frame style clearly visible behind natural subtle glass transparency."
        ),

        // 21-24: CREATIVE & FUN
        ImageEditPrompt(
            id = "p21",
            title = "3D Toy Figurine Collectible",
            category = PromptCategory.CREATIVE,
            eli5Summary = "Turns a person or pet into a cute glossy miniature toy figure standing on a desk.",
            recommendedTool = "ChatGPT / Midjourney",
            promptText = "Reimagine the subject as a charming stylized 3D collectible figurine with smooth matte vinyl texture, recognizable hairstyle, glasses, and outfit colors, standing on a round wooden display base in soft studio lighting, macro toy photography."
        ),
        ImageEditPrompt(
            id = "p22",
            title = "Animated Storybook Watercolor",
            category = PromptCategory.CREATIVE,
            eli5Summary = "Paints your favorite photo like a cozy hand-painted picture book page.",
            recommendedTool = "Midjourney / ChatGPT",
            promptText = "Repaint this scene as a warm hand-painted watercolor and ink storybook illustration on cold-press cotton paper, preserving the likeness and pose, featuring gentle brush washes, sunlit paper highlights, and charming cozy atmosphere."
        ),
        ImageEditPrompt(
            id = "p23",
            title = "Match 4 Seasons Split Look",
            category = PromptCategory.CREATIVE,
            eli5Summary = "Gives an outdoor landscape magical autumn leaves, blossom petals, or crisp golden light.",
            recommendedTool = "Gemini / Firefly",
            promptText = "Transform the trees and ground around the subject into warm autumn foliage with amber and copper fallen leaves, soft crisp afternoon sky light, keeping the central path and person completely unchanged in natural scale."
        ),
        ImageEditPrompt(
            id = "p24",
            title = "Vintage 1990s Analog Film",
            category = PromptCategory.CREATIVE,
            eli5Summary = "Gives modern phone photos nostalgic 90s disposable-camera warmth and color.",
            recommendedTool = "Gemini / Flux",
            promptText = "Restyle the lighting and color grade to look like an authentic 1990s 35mm consumer film snapshot — slightly warm highlights, subtle green-tinted shadows, gentle organic film grain, soft lens halation, keeping subjects 100% unaltered."
        )
    )
}
