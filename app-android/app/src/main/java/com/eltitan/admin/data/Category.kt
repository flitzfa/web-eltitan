package com.eltitan.admin.data

import java.util.UUID

data class Category(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val icon: String = "✨"
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "name" to name,
            "icon" to icon
        )
    }

    companion object {
        fun fromMap(docId: String, map: Map<String, Any>): Category {
            val name = map["name"] as? String ?: ""
            val icon = map["icon"] as? String ?: "✨"
            return Category(
                id = docId,
                name = name,
                icon = icon
            )
        }
    }
}
