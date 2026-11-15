package com.pbl4.food.v2.data

import org.json.JSONObject

/** Một từ khoá đã tìm (GET /users/me/search-history; server xếp mới nhất trước). */
data class SearchEntry(val id: Long, val keyword: String)

internal fun parseSearchEntry(o: JSONObject) = SearchEntry(o.optLong("history_id"), o.optString("keyword"))

/**
 * Chip "Gần đây" ở Tìm kiếm (Claude chat duyệt 15/11, không cần mockup): tối đa [limit] từ khoá KHÁC NHAU (không phân
 * biệt hoa thường, bỏ khoảng trắng thừa), mới nhất trước. Server không gộp trùng (mỗi lần tìm là 1 dòng) nên gộp ở đây.
 */
fun recentKeywords(entries: List<SearchEntry>, limit: Int = 5): List<String> =
    entries.map { it.keyword.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(limit)

/**
 * Lịch sử tìm kiếm của tài khoản (bỏ "sửa từ khoá" của app cũ, Claude chat duyệt 15/11). Chưa đăng nhập: không lưu,
 * không đọc (trả rỗng). Xoá 1 chip = xoá mọi dòng cùng từ khoá đó (server có thể có nhiều dòng trùng).
 */
class SearchHistoryRepository(private val auth: AuthRepository) {
    private fun loggedIn() = auth.session.value != null

    /** 30 dòng mới nhất (1 trang tối đa của server). */
    suspend fun entries(): List<SearchEntry> =
        if (!loggedIn()) emptyList()
        else (auth.authed("GET", "/users/me/search-history?page=1&size=30") as JSONObject).items().map(::parseSearchEntry)

    suspend fun recent(limit: Int = 5): List<String> = recentKeywords(entries(), limit)

    /** Ghi 1 lần tìm (POST, keyword ≤ 255 ký tự, không được rỗng). */
    suspend fun record(keyword: String) {
        val k = keyword.trim().take(255)
        if (k.isEmpty() || !loggedIn()) return
        auth.authed("POST", "/users/me/search-history", JSONObject().put("keyword", k))
    }

    suspend fun remove(keyword: String) {
        if (!loggedIn()) return
        entries().filter { it.keyword.trim().equals(keyword.trim(), ignoreCase = true) }
            .forEach { auth.authed("DELETE", "/users/me/search-history/${it.id}") }
    }

    suspend fun clear() {
        if (loggedIn()) auth.authed("DELETE", "/users/me/search-history")
    }
}
