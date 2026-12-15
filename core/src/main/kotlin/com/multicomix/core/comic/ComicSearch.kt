package com.multicomix.core.comic

import com.multicomix.core.content.Content
import com.multicomix.core.model.Paged

/**
 * 搜索筛选组（对应 JM 的排序/日期/分类、Pica 的分类/排序、EH 的标签/分类/页码范围等）。
 *
 * [id] 是稳定的内部键，[label] 给界面显示；请求里只带 [SearchFilterOption.id]。
 */
data class SearchFilterOption(
    val id: String,
    val label: String,
    val description: String? = null,
    val extra: Map<String, String> = emptyMap(),
)

data class SearchFilterGroup(
    val id: String,
    val label: String,
    val options: List<SearchFilterOption>,
    /** 是否允许多选；false 时请求里该组最多一个 option。 */
    val multiple: Boolean = false,
    val extra: Map<String, String> = emptyMap(),
)

data class ComicSearchRequest(
    val query: String = "",
    val page: Int = 1,
    /** groupId → selected option ids。 */
    val filters: Map<String, Set<String>> = emptyMap(),
    /** 源特有的附加参数；不放进公开 UI 的键值。 */
    val extra: Map<String, String> = emptyMap(),
)

/**
 * 带筛选的搜索。
 *
 * 基础 `ContentSource.search(query, page)` 仍然可用；需要筛选、排序、分类时走这里。
 * 界面先取 [searchFilters] 渲染筛选器，再提交 [search]；不要出现无响应控件。
 */
interface ComicSearchSource {
    suspend fun searchFilters(): Result<List<SearchFilterGroup>>
    suspend fun search(request: ComicSearchRequest): Result<Paged<Content>>
}

data class ComicCategory(
    val id: String,
    val label: String,
    val description: String? = null,
    val coverUrl: String? = null,
)

data class RankingBoard(
    val id: String,
    val title: String,
    val description: String? = null,
)

/**
 * 发现类能力：分类、热词、随机推荐、排行榜。
 * 三家不一定都支持；没有的源不实现对应接口，界面就不显示入口。
 */
interface ComicDiscoverySource {
    suspend fun categories(): Result<List<ComicCategory>>

    /** 搜索热词/热标签。 */
    suspend fun hotSearchWords(): Result<List<String>>

    suspend fun random(count: Int = 1): Result<List<Content>>

    suspend fun rankingBoards(): Result<List<RankingBoard>>
    suspend fun ranking(boardId: String, page: Int = 1): Result<Paged<Content>>
}
