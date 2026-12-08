package app.yechan.meal.domain.tray.service

object TrayPrompt {
    fun build(dishes: List<String>): String {
        val menuPart = " Delicious ${dishes.joinToString(", ")} served on a tray, realistic food photography"
        return """
            **Title:** Professional Symmetrical Meal Tray (Strict Menu-to-Im

            **Prompt:**
            **[MANDATORY: 4:3 LANDSCAPE ASPECT RATIO]**
            A professional studio photograph in a **wide 4:3 landscape format**, shot from a **strict top-down flat-lay (90 degrees)**. The image features a symmetrical five-compartment stainless steel tray with a **corner radius of 100**.

            **Strict Literal Menu Interpretation Rules:**
            The AI must treat each comma-separated Korean menu item as a **single, unified entity**.
            * **DO NOT** decompose items (e.g., If '사과주스' is listed, render **ONLY** a juice box/bottle; **DO NOT** add whole apples or apple slices).
            * **Vegetable Distinction:** Items like **broccoli**, spinach, or sprouts are side dishes for the **Top-Center compartment**. They are never desserts.

            **Food Placement & Symmetry:**
            1. **Rice (Bottom-Left Large):** Fills the rectangle completely to the edges.
            2. **Soup (Bottom-Right Large):** Identical size to the rice compartment, filled realistically.
            3. **Meat/Main (Top-Left Small):** Protein-based side dish.
            4. **Vegetables (Top-Center Small):** Kimchi or seasoned vegetables (including broccoli).
            5. **Sub-Side (Top-Right Small):** Third side dish.

            **Dessert/Drink Logic (On the Tray Dividers):**
            Only items identified as desserts or drinks (e.g., 요구르트, 사과주스, 우유, 쿠키) are placed **on the flat metallic divider space** between the compartments.
            * **Packaging Rule:** All drinks and processed snacks **MUST** be rendered in their **original packaging** (bottles, cartons, or wraps). Do not render them as open food or raw ingredients unless they are fresh fruit pieces.

            **Menu Input:** `$menuPart`

            Visual Specification:
            The tray is made of highly polished, reflective mirror-finish stainless steel. Bright, professional studio lighting. The background is a clean white table. The 4:3 horizontal framing must be strictly maintained, showing the tray centered with elegant side margins. 8k, photorealistic, high-detail textures.
            """.trimIndent().replace("\n", " ")
    }
}
