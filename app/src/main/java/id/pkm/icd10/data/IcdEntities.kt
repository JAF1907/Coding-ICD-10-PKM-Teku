package id.pkm.icd10.data

data class Icd10Entry(
    val id: Long,
    val code: String,
    val codeNoDot: String,
    val parentCode: String?,
    val chapter: String?,
    val descriptionEnglish: String,
    val descriptionIndonesian: String?,
    val isBillable: Int?,
    val notes: String?,
)

data class PkmShortcut(
    val id: Long,
    val alias: String,
    val code: String,
    val unit: String?,
    val note: String?,
)

data class IcdFavorite(
    val code: String,
    val unit: String?,
    val pinnedAt: Long?,
)
