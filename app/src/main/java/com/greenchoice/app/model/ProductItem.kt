package com.greenchoice.app.model

data class ProductItem(
    val id: String,
    val name: String,
    val originalProduct: String,
    val benefit: String,
    val grade: String,
    val score: Int,
    val iconEmoji: String,
    val category: String,
    val price: String,
    val description: String,
    val materials: List<String>,
    val whyBetter: String,
    val co2SavedPerUnit: String
)

data class ChatMessage(
    val id: String,
    val text: String,
    val isFromUser: Boolean,
    val timestamp: String
)

data class PurchaseHistoryItem(
    val id: String,
    val productName: String,
    val date: String,
    val grade: String,
    val benefit: String,
    val iconEmoji: String
)

data class AchievementItem(
    val id: String,
    val title: String,
    val description: String,
    val iconEmoji: String,
    val isUnlocked: Boolean
)

data class MonthProgress(
    val month: String,
    val co2Kg: Float,
    val isCurrent: Boolean = false
)

object MockData {
    val sampleProducts = listOf(
        ProductItem(
            id = "1",
            name = "Bamboo Biodegradable Toothbrush",
            originalProduct = "Standard plastic toothbrush",
            benefit = "92% less plastic footprint",
            grade = "Grade A",
            score = 94,
            iconEmoji = "🎋",
            category = "Personal Care",
            price = "$4.50",
            description = "Crafted from sustainably cultivated MOSO bamboo, naturally antimicrobial and fully compostable. Paired with castor-bean bio-based bristles for effective dental cleaning without petroleum plastic.",
            materials = listOf("100% Organic MOSO Bamboo", "Castor Bean Bio-Nylon Bristles", "Kraft Paper Compostable Box"),
            whyBetter = "Standard plastic toothbrushes take 500+ years to degrade in landfills. Bamboo handles decompose in household compost within 6 months while sequestering atmospheric carbon during growth.",
            co2SavedPerUnit = "0.24 kg CO₂ per brush"
        ),
        ProductItem(
            id = "2",
            name = "Eco Laundry Detergent Sheets",
            originalProduct = "Standard liquid jug (2.5L)",
            benefit = "80% less shipping carbon",
            grade = "Grade A+",
            score = 98,
            iconEmoji = "📦",
            category = "Household",
            price = "$14.99 (60 loads)",
            description = "Ultra-concentrated, plant-based laundry detergent pressed into dissolvable sheets. Zero bulky plastic jugs, zero water weight shipping, and 100% biodegradable formula.",
            materials = listOf("Plant-derived Surfactants", "Coconut Oil Extract", "Enzyme Complex", "Recycled Cardboard Packaging"),
            whyBetter = "Traditional liquid detergents are up to 85% water, generating massive transportation emissions and leaving unrecyclable HDPE plastic jugs. These sheets eliminate heavy water shipping and plastic entirely.",
            co2SavedPerUnit = "1.8 kg CO₂ per box"
        ),
        ProductItem(
            id = "3",
            name = "Organic Solid Shampoo Bar",
            originalProduct = "3 single-use plastic bottles",
            benefit = "75% less plastic & water waste",
            grade = "Grade A",
            score = 92,
            iconEmoji = "🧼",
            category = "Personal Care",
            price = "$9.95",
            description = "Rich, waterless solid shampoo bar enriched with cold-pressed argan oil and organic shea butter. Delivers 80+ washes, equivalent to three 250ml liquid shampoo bottles.",
            materials = listOf("Organic Argan Oil", "Raw Shea Butter", "Hydrolyzed Oats", "Biodegradable Vegetable Wax Wrapper"),
            whyBetter = "Replaces 3 single-use plastic shampoo bottles per bar. Manufactured using 95% less water with zero microplastics or synthetic silicones.",
            co2SavedPerUnit = "0.65 kg CO₂ per bar"
        )
    )

    val suggestedQuestions = listOf(
        "Is this product sustainable?",
        "Suggest an eco-friendly alternative.",
        "Which material is better for the environment?",
        "Explain a product's eco-score.",
        "How can I reduce plastic waste while shopping?"
    )

    val purchaseHistory = listOf(
        PurchaseHistoryItem("h1", "Bamboo Toothbrush (Pack of 4)", "Nov 14, 2026", "Grade A", "0.96 kg CO₂ saved", "🎋"),
        PurchaseHistoryItem("h2", "Eco Laundry Detergent Sheets", "Nov 02, 2026", "Grade A+", "1.80 kg CO₂ saved", "📦"),
        PurchaseHistoryItem("h3", "Solid Shampoo & Body Bar", "Oct 28, 2026", "Grade A", "0.65 kg CO₂ saved", "🧼"),
        PurchaseHistoryItem("h4", "Reusable Organic Cotton Produce Bags", "Oct 19, 2026", "Grade A+", "2.10 kg CO₂ saved", "🛍️")
    )

    val achievements = listOf(
        AchievementItem("a1", "First Sustainable Purchase", "Began your conscious shopping journey", "🌱", true),
        AchievementItem("a2", "Plastic Saver", "Saved over 3kg of single-use plastic", "🌟", true),
        AchievementItem("a3", "Green Shopper", "Completed 5 consecutive eco-swaps", "🌿", false)
    )

    val monthlyProgress = listOf(
        MonthProgress("Jun", 4.2f),
        MonthProgress("Jul", 6.8f),
        MonthProgress("Aug", 8.4f),
        MonthProgress("Sep", 11.1f),
        MonthProgress("Oct", 12.8f),
        MonthProgress("Nov", 14.2f, isCurrent = true)
    )
}
