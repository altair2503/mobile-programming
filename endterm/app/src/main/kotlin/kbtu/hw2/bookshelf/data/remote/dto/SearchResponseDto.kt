package kbtu.hw2.bookshelf.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Response of Open Library `GET /search.json`. */
data class SearchResponseDto(
    @SerializedName("numFound") val numFound: Int = 0,
    @SerializedName("docs") val docs: List<BookDocDto> = emptyList(),
)

data class BookDocDto(
    @SerializedName("key") val key: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("author_name") val authorNames: List<String>? = null,
    @SerializedName("cover_i") val coverId: Long? = null,
    @SerializedName("first_publish_year") val firstPublishYear: Int? = null,
    @SerializedName("number_of_pages_median") val pagesMedian: Int? = null,
    @SerializedName("subject") val subjects: List<String>? = null,
)
