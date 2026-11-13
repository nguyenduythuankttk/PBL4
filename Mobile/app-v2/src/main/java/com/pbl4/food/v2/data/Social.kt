package com.pbl4.food.v2.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Món rút gọn (GET /foods): đủ để đổi food_id <-> mã món (label) và hiện tên. */
data class FoodBrief(val id: Long, val name: String, val label: String)

/** Bài đăng cộng đồng (GET /posts, MongoDB). */
data class Post(
    val id: String,
    val userId: String,
    val author: String,
    val avatarUrl: String?,
    val caption: String?,
    val images: List<String>,
    val reactions: Map<String, Int>,
    val reactionCount: Int,
    val myReaction: String?,
    val commentCount: Int,
    val createdAtMillis: Long?,
)

data class Comment(val id: String, val author: String, val avatarUrl: String?, val content: String)

internal fun parseFoodBrief(o: JSONObject) = FoodBrief(o.getLong("food_id"), o.optString("name"), o.optString("label"))

internal fun parsePost(o: JSONObject): Post {
    val author = o.optJSONObject("author")
    val images = o.optJSONArray("images") ?: JSONArray()
    val reactions = o.optJSONObject("reactions")
    return Post(
        id = o.optString("post_id"),
        userId = o.optString("user_id"),
        author = author?.optString("username")?.takeIf { it.isNotBlank() } ?: "?",
        avatarUrl = author?.stringOrNull("avatar_url")?.takeIf { it.isNotBlank() },
        caption = o.stringOrNull("caption")?.takeIf { it.isNotBlank() },
        images = (0 until images.length()).mapNotNull { images.optString(it).takeIf { s -> s.isNotBlank() } },
        reactions = reactions?.keys()?.asSequence()?.associateWith { reactions.optInt(it) } ?: emptyMap(),
        reactionCount = o.optInt("reaction_count"),
        myReaction = o.stringOrNull("my_reaction")?.takeIf { it.isNotBlank() },
        commentCount = o.optInt("comment_count"),
        createdAtMillis = o.stringOrNull("created_at")?.let { parseServerTime(it) },
    )
}

internal fun parseComment(o: JSONObject): Comment {
    val author = o.optJSONObject("author")
    return Comment(
        id = o.optString("comment_id"),
        author = author?.optString("username")?.takeIf { it.isNotBlank() } ?: "?",
        avatarUrl = author?.stringOrNull("avatar_url")?.takeIf { it.isNotBlank() },
        content = o.stringOrNull("content").orEmpty(),
    )
}

internal fun JSONObject.items(): List<JSONObject> {
    val arr = optJSONArray("items") ?: return emptyList()
    return (0 until arr.length()).map { arr.getJSONObject(it) }
}

/** Danh sách món + tìm món (GET /foods?q=). Server tối đa 30 món / trang: trang đầu đủ 30 món của model. */
class FoodCatalog(private val http: HttpClient) {
    suspend fun all(): List<FoodBrief> = (http.call("GET", "/foods?page=1&size=30") as JSONObject).items().map(::parseFoodBrief)

    suspend fun search(q: String): List<FoodBrief> =
        (http.call("GET", "/foods?page=1&size=20&q=${enc(q)}") as JSONObject).items().map(::parseFoodBrief)
}

/** Món / quán đã bấm tim (GET /users/me/favorites/foods|stores, tối đa 30 / trang). Trả danh sách id. */
class FavoriteRepository(private val auth: AuthRepository) {
    suspend fun foodIds(): List<Long> = ids("foods", "food_id")

    /** Món có trong yêu thích không: 200 = có, 404 = không. */
    suspend fun isFood(id: Long): Boolean = try {
        auth.authed("GET", "/users/me/favorites/foods/$id"); true
    } catch (e: ApiException) {
        if (e.status == 404) false else throw e
    }

    /** Thêm / bỏ món yêu thích (tim ở Trang 6). Đã có (409) hoặc đã bỏ (404) coi như thành công. */
    suspend fun setFood(id: Long, favorite: Boolean) {
        try {
            if (favorite) auth.authed("POST", "/users/me/favorites/foods", JSONObject().put("food_id", id))
            else auth.authed("DELETE", "/users/me/favorites/foods/$id")
        } catch (e: ApiException) {
            if (!(favorite && e.status == 409) && !(!favorite && e.status == 404)) throw e
        }
    }
    suspend fun storeIds(): List<Long> = ids("stores", "store_id")

    private suspend fun ids(kind: String, key: String): List<Long> {
        val out = mutableListOf<Long>()
        for (page in 1..10) {
            val items = (auth.authed("GET", "/users/me/favorites/$kind?page=$page&size=30") as JSONObject).items()
            out += items.map { it.optLong(key) }
            if (items.size < 30) break
        }
        return out
    }
}

/** Cộng đồng: bảng tin, cảm xúc, bình luận, đăng bài (ảnh phải tải lên qua POST /uploads trước). */
class PostRepository(private val http: HttpClient, private val auth: AuthRepository) {
    /** Có đăng nhập để server trả my_reaction (API cho xem không cần đăng nhập). */
    suspend fun feed(page: Int = 1): List<Post> =
        (auth.authed("GET", "/posts?page=$page&size=20") as JSONObject).items().map(::parsePost)

    /** Bài của 1 người: GET /posts chưa lọc theo người (Cần backend: ?user_id=), tạm đọc tối đa [maxPages] trang rồi lọc. */
    suspend fun byUser(userId: String, maxPages: Int = 5): List<Post> {
        val out = mutableListOf<Post>()
        for (page in 1..maxPages) {
            val items = (auth.authed("GET", "/posts?page=$page&size=30") as JSONObject).items().map(::parsePost)
            out += items.filter { it.userId == userId }
            if (items.size < 30) break
        }
        return out
    }

    suspend fun get(id: String): Post = parsePost(auth.authed("GET", "/posts/$id") as JSONObject)

    suspend fun comments(id: String): List<Comment> =
        (auth.authed("GET", "/posts/$id/comments?page=1&size=30") as JSONObject).items().map(::parseComment)

    suspend fun addComment(id: String, content: String) {
        auth.authed("POST", "/posts/$id/comments", JSONObject().put("content", content))
    }

    /** Thả / đổi cảm xúc (server trả bài đã cập nhật). [type] null = gỡ cảm xúc. */
    suspend fun react(id: String, type: String?): Post? =
        if (type == null) {
            auth.authed("DELETE", "/posts/$id/reaction"); null
        } else {
            parsePost(auth.authed("PUT", "/posts/$id/reaction", JSONObject().put("type", type)) as JSONObject)
        }

    suspend fun create(caption: String?, imageUrl: String) {
        val body = JSONObject().put("image_urls", JSONArray().put(imageUrl))
        if (!caption.isNullOrBlank()) body.put("caption", caption.trim())
        auth.authed("POST", "/posts", body)
    }

    /** Tải 1 ảnh JPEG lên (POST /uploads, multipart, trường "image") -> URL ảnh. Hết hạn token thì gia hạn 1 lần. */
    suspend fun upload(jpeg: ByteArray): String {
        val token = auth.session.value?.access ?: throw ApiException(401, ErrorMessages.SESSION_EXPIRED)
        return try {
            uploadOnce(jpeg, token)
        } catch (e: ApiException) {
            if (e.status != 401) throw e
            auth.authed("GET", "/users/me") // gọi nhẹ 1 API để AuthRepository tự gia hạn token
            uploadOnce(jpeg, auth.session.value?.access ?: throw e)
        }
    }

    private suspend fun uploadOnce(jpeg: ByteArray, token: String): String = withContext(Dispatchers.IO) {
        val boundary = "bump" + System.currentTimeMillis()
        val conn = URL("${AppGraph.apiUrl}/api/v1/uploads").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 8_000
            conn.readTimeout = 30_000
            conn.doOutput = true
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            conn.outputStream.use { out ->
                out.write("--$boundary\r\nContent-Disposition: form-data; name=\"image\"; filename=\"post.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".toByteArray())
                out.write(jpeg)
                out.write("\r\n--$boundary--\r\n".toByteArray())
            }
            val code = conn.responseCode
            val text = (if (code < 400) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code >= 400) throw ApiException(code, runCatching { JSONObject(text).optString("error") }.getOrDefault(""))
            JSONObject(text).getString("url")
        } catch (e: IOException) {
            throw ApiException(0, HttpClient.NETWORK)
        } finally {
            conn.disconnect()
        }
    }
}

internal fun enc(s: String): String = java.net.URLEncoder.encode(s.trim(), "UTF-8")
