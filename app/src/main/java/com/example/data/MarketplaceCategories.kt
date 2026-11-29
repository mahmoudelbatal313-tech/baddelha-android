package com.example.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class MarketplaceCategory(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val icon: ImageVector,
    val accentColor: Color = Color(0xFF087D70),
    val isServiceCategory: Boolean = false,
    val isFeatureFlagged: Boolean = false
) {
    fun label(isArabic: Boolean): String = if (isArabic) nameAr else nameEn
}

object MarketplaceCategories {
    val activeCategories: List<MarketplaceCategory> = listOf(
        MarketplaceCategory("cars", "السيارات والمركبات", "Cars & Vehicles", Icons.Rounded.DirectionsCar, Color(0xFF1E40AF)),
        MarketplaceCategory("real_estate", "شقق وعقارات", "Real Estate", Icons.Rounded.Apartment, Color(0xFF0F766E)),
        MarketplaceCategory("mobile_phones", "موبايلات", "Mobile Phones", Icons.Rounded.Smartphone, Color(0xFF087D70)),
        MarketplaceCategory("electronics", "إلكترونيات", "Electronics", Icons.Rounded.DevicesOther, Color(0xFF2563EB)),
        MarketplaceCategory("computers", "كمبيوتر", "Computers", Icons.Rounded.Computer, Color(0xFF4F46E5)),
        MarketplaceCategory("home_appliances", "أجهزة منزلية", "Appliances", Icons.Rounded.Kitchen, Color(0xFF0284C7)),
        MarketplaceCategory("furniture", "أثاث", "Furniture", Icons.Rounded.Chair, Color(0xFFB45309)),
        MarketplaceCategory("clothes", "ملابس", "Clothes", Icons.Rounded.Checkroom, Color(0xFFDB2777)),
        MarketplaceCategory("baby_kids", "مستلزمات الأطفال", "Baby & Kids", Icons.Rounded.ChildCare, Color(0xFFEC4899)),
        MarketplaceCategory("books", "كتب", "Books", Icons.AutoMirrored.Rounded.MenuBook, Color(0xFF7C3AED)),
        MarketplaceCategory("antiques", "التحف والأنتيكات", "Antiques & Vintage", Icons.Rounded.AutoAwesome, Color(0xFFB45309)),
        MarketplaceCategory("collectibles", "مقتنيات", "Collectibles", Icons.Rounded.WorkspacePremium, Color(0xFFD97706)),
        MarketplaceCategory("sports", "رياضة", "Sports", Icons.Rounded.FitnessCenter, Color(0xFF16A34A)),
        MarketplaceCategory("photography", "تصوير", "Photography", Icons.Rounded.CameraAlt, Color(0xFF0D9488)),
        MarketplaceCategory("tools", "عدد وأدوات", "Tools", Icons.Rounded.Build, Color(0xFF475569)),
        MarketplaceCategory("services", "خدمات", "Services", Icons.Rounded.Handyman, Color(0xFFEA580C), isServiceCategory = true),
        MarketplaceCategory("other", "منتجات أخرى", "Other Items", Icons.Rounded.Category, Color(0xFF64748B))
    )

    val controlledFlaggedCategories: List<MarketplaceCategory> = emptyList()

    val allCategories: List<MarketplaceCategory> = activeCategories + controlledFlaggedCategories

    fun findById(id: String): MarketplaceCategory =
        allCategories.firstOrNull { it.id == id } ?: activeCategories.first()

    fun iconForKey(key: String): ImageVector = when (key.lowercase()) {
        "cars", "car" -> Icons.Rounded.DirectionsCar
        "real_estate", "apartment" -> Icons.Rounded.Apartment
        "mobile_phones", "phone" -> Icons.Rounded.Smartphone
        "electronics" -> Icons.Rounded.DevicesOther
        "computers" -> Icons.Rounded.Computer
        "home_appliances" -> Icons.Rounded.Kitchen
        "furniture" -> Icons.Rounded.Chair
        "clothes" -> Icons.Rounded.Checkroom
        "baby_kids" -> Icons.Rounded.ChildCare
        "books" -> Icons.AutoMirrored.Rounded.MenuBook
        "antiques" -> Icons.Rounded.AutoAwesome
        "collectibles" -> Icons.Rounded.WorkspacePremium
        "sports" -> Icons.Rounded.FitnessCenter
        "photography" -> Icons.Rounded.CameraAlt
        "tools" -> Icons.Rounded.Build
        "services" -> Icons.Rounded.Handyman
        else -> Icons.Rounded.Category
    }
}
