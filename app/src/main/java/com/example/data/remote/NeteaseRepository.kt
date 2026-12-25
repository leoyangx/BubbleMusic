package com.example.data.remote

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.palette.graphics.Palette
import com.example.data.local.DspPreferencesStore
import com.example.data.local.MusicDao
import com.example.data.local.NeteaseAccountSession
import com.example.data.local.OnlineAudioQuality
import com.example.data.local.TrackEntity
import com.example.data.local.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class NeteaseRepository(
    private val context: Context,
    private val dao: MusicDao,
    private val preferences: DspPreferencesStore
) {
    @Volatile
    private var cachedActiveCookie: String = ""

    private val cookieInitMutex = Mutex()
    private val urlCache = ConcurrentHashMap<String, ResolvedStreamInfo>()
    private val lyricCache = ConcurrentHashMap<Long, String>()

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val apiPair: Pair<NeteaseApiService, OkHttpClient> by lazy {
        NeteaseApiService.create(cookieProvider = { cachedActiveCookie })
    }

    private val api: NeteaseApiService get() = apiPair.first

    suspend fun getAccountSession(): NeteaseAccountSession = preferences.accountSessionFlow.first()

    /**
     * Ensures there is always an active Cookie available:
     * 1. Logged-in user's persisted NetEase cookie (highest priority)
     * 2. Persisted anonymous guest cookie
     * 3. Freshly provisioned /register/anonimous guest cookie
     */
    suspend fun ensureSessionCookie(): String = withContext(Dispatchers.IO) {
        if (cachedActiveCookie.isNotBlank()) return@withContext cachedActiveCookie

        cookieInitMutex.withLock {
            if (cachedActiveCookie.isNotBlank()) return@withLock cachedActiveCookie
            val session = preferences.accountSessionFlow.first()
            if (session.activeCookie.isNotBlank()) {
                cachedActiveCookie = session.activeCookie
                return@withLock cachedActiveCookie
            }

            try {
                val raw = api.registerAnonymous().string()
                val json = JSONObject(raw)
                val guestCookie = json.optString("cookie").trim()
                if (guestCookie.isNotEmpty()) {
                    preferences.saveGuestCookie(guestCookie)
                    cachedActiveCookie = guestCookie
                }
            } catch (_: Throwable) {
                // Keep empty if offline; callers handle network errors gracefully
            }
            cachedActiveCookie
        }
    }

    suspend fun createQrLogin(): ApiResult<QrLoginSession> = withContext(Dispatchers.IO) {
        try {
            val keyJson = JSONObject(api.getQrKey().string())
            val key = keyJson.optJSONObject("data")?.optString("unikey").orEmpty()
            if (key.isBlank()) {
                return@withContext ApiResult.Error("无法获取网易云登录二维码，请稍后重试")
            }

            val createJson = JSONObject(api.createQr(key = key, qrimg = true).string())
            val data = createJson.optJSONObject("data")
            val qrImg = data?.optString("qrimg").orEmpty()
            val qrUrl = data?.optString("qrurl").orEmpty()
            if (qrImg.isBlank()) {
                return@withContext ApiResult.Error("二维码生成失败，请点击刷新")
            }

            ApiResult.Success(
                QrLoginSession(
                    key = key,
                    qrImageBase64 = qrImg,
                    qrUrl = qrUrl
                )
            )
        } catch (t: Throwable) {
            ApiResult.Error("网络连接异常：${t.localizedMessage ?: "请检查网络"}")
        }
    }

    suspend fun pollQrLogin(key: String): QrPollState = withContext(Dispatchers.IO) {
        try {
            val json = JSONObject(api.checkQr(key = key).string())
            when (val code = json.optInt("code", -1)) {
                800 -> QrPollState.Expired
                801 -> QrPollState.WaitingScan
                802 -> QrPollState.WaitingConfirm(
                    nickname = json.optString("nickname"),
                    avatarUrl = normalizeImageUrl(json.optString("avatarUrl"), 200)
                )
                803 -> {
                    val cookie = json.optString("cookie").trim()
                    if (cookie.isBlank()) {
                        return@withContext QrPollState.Failed("登录凭证为空，请重试")
                    }
                    cachedActiveCookie = cookie
                    val profile = fetchProfileForCookie(cookie)
                    preferences.saveUserAccount(
                        cookie = cookie,
                        userId = profile.userId,
                        nickname = profile.nickname.ifBlank { "网易云音乐用户" },
                        avatarUrl = profile.avatarUrl,
                        vipType = profile.vipType
                    )
                    // Clear cached stream URLs so VIP lossless / Hi-Res unlocks immediately
                    urlCache.clear()
                    QrPollState.Success(
                        cookie = cookie,
                        userId = profile.userId,
                        nickname = profile.nickname.ifBlank { "网易云音乐用户" },
                        avatarUrl = profile.avatarUrl,
                        vipType = profile.vipType
                    )
                }
                else -> QrPollState.Failed(json.optString("message").ifBlank { "扫码状态异常 ($code)" })
            }
        } catch (t: Throwable) {
            QrPollState.Failed("轮询异常：${t.localizedMessage ?: "网络中断"}")
        }
    }

    suspend fun refreshLoggedInProfile(): NeteaseAccountSession = withContext(Dispatchers.IO) {
        val current = preferences.accountSessionFlow.first()
        if (current.userCookie.isBlank()) {
            ensureSessionCookie()
            return@withContext preferences.accountSessionFlow.first()
        }
        cachedActiveCookie = current.userCookie
        val profile = fetchProfileForCookie(current.userCookie)
        if (profile.userId > 0L) {
            preferences.saveUserAccount(
                cookie = current.userCookie,
                userId = profile.userId,
                nickname = profile.nickname.ifBlank { current.nickname },
                avatarUrl = profile.avatarUrl.ifBlank { current.avatarUrl },
                vipType = profile.vipType
            )
        }
        preferences.accountSessionFlow.first()
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        try {
            api.logout()
        } catch (_: Throwable) {
        }
        preferences.clearUserAccount()
        urlCache.clear()
        val guest = preferences.accountSessionFlow.first().guestCookie
        cachedActiveCookie = guest
        if (cachedActiveCookie.isBlank()) {
            ensureSessionCookie()
        }
    }

    private suspend fun fetchProfileForCookie(cookie: String): NeteaseAccountSession {
        return try {
            val raw = api.getLoginStatus(cookie = cookie).string()
            val root = JSONObject(raw)
            val data = root.optJSONObject("data") ?: root
            val profile = data.optJSONObject("profile")
            val account = data.optJSONObject("account")
            val uid = profile?.optLong("userId", 0L)?.takeIf { it > 0L }
                ?: account?.optLong("id", 0L)
                ?: 0L
            val nickname = profile?.optString("nickname").orEmpty()
            val avatar = normalizeImageUrl(profile?.optString("avatarUrl").orEmpty(), 240)
            val vipType = profile?.optInt("vipType", 0) ?: account?.optInt("vipType", 0) ?: 0
            NeteaseAccountSession(
                userCookie = cookie,
                userId = uid,
                nickname = nickname,
                avatarUrl = avatar,
                vipType = vipType
            )
        } catch (_: Throwable) {
            NeteaseAccountSession(userCookie = cookie, userId = 1L, nickname = "网易云音乐用户")
        }
    }

    suspend fun fetchPersonalizedPlaylists(limit: Int = 18): ApiResult<List<OnlinePlaylistCard>> =
        withContext(Dispatchers.IO) {
            ensureSessionCookie()
            try {
                val json = JSONObject(api.getPersonalizedPlaylists(limit).string())
                val arr = json.optJSONArray("result") ?: JSONArray()
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            OnlinePlaylistCard(
                                id = obj.optLong("id"),
                                name = obj.optString("name"),
                                coverUrl = normalizeImageUrl(obj.optString("picUrl"), 500),
                                playCount = obj.optLong("playCount"),
                                trackCount = obj.optInt("trackCount"),
                                description = obj.optString("copywriter")
                            )
                        )
                    }
                }
                ApiResult.Success(list)
            } catch (t: Throwable) {
                ApiResult.Error("精选歌单加载失败：${t.localizedMessage ?: "网络不可用"}")
            }
        }

    suspend fun fetchPersonalizedNewSongs(limit: Int = 18): ApiResult<List<TrackEntity>> =
        withContext(Dispatchers.IO) {
            ensureSessionCookie()
            try {
                val json = JSONObject(api.getPersonalizedNewSongs(limit).string())
                val arr = json.optJSONArray("result") ?: JSONArray()
                val localMap = dao.getAllLocalTracks().associateBy { it.id }
                val tracks = buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val song = item.optJSONObject("song") ?: continue
                        val picUrl = item.optString("picUrl")
                            .ifBlank { song.optJSONObject("album")?.optString("picUrl").orEmpty() }
                        val parsed = parseLegacySongObject(song, picUrl, moodTag = "新歌首发")
                        add(mergeWithSavedState(parsed, localMap))
                    }
                }
                ApiResult.Success(tracks)
            } catch (t: Throwable) {
                ApiResult.Error("新歌速递加载失败：${t.localizedMessage ?: "网络不可用"}")
            }
        }

    suspend fun fetchTopLists(): ApiResult<List<OnlineChartSummary>> =
        withContext(Dispatchers.IO) {
            ensureSessionCookie()
            try {
                val json = JSONObject(api.getTopListDetail().string())
                val arr = json.optJSONArray("list") ?: JSONArray()
                val charts = buildList {
                    for (i in 0 until minOf(arr.length(), 10)) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val previewArr = obj.optJSONArray("tracks") ?: JSONArray()
                        val previews = buildList {
                            for (j in 0 until previewArr.length()) {
                                val tObj = previewArr.optJSONObject(j) ?: continue
                                val first = tObj.optString("first")
                                val second = tObj.optString("second")
                                if (first.isNotBlank()) {
                                    add("$first - $second")
                                }
                            }
                        }
                        add(
                            OnlineChartSummary(
                                id = obj.optLong("id"),
                                name = obj.optString("name"),
                                coverUrl = normalizeImageUrl(obj.optString("coverImgUrl"), 400),
                                updateFrequency = obj.optString("updateFrequency"),
                                description = obj.optString("description"),
                                topTracksPreview = previews
                            )
                        )
                    }
                }
                ApiResult.Success(charts)
            } catch (t: Throwable) {
                ApiResult.Error("热歌榜单加载失败：${t.localizedMessage ?: "网络不可用"}")
            }
        }

    suspend fun fetchDailyRecommendSongs(): ApiResult<List<TrackEntity>> =
        withContext(Dispatchers.IO) {
            ensureSessionCookie()
            try {
                val json = JSONObject(api.getDailyRecommendSongs().string())
                val data = json.optJSONObject("data")
                val arr = data?.optJSONArray("dailySongs") ?: JSONArray()
                val tracks = parseModernSongsArray(arr, moodTag = "每日推荐")
                if (tracks.isEmpty()) {
                    ApiResult.Error("请扫码登录网易云解锁每日推荐")
                } else {
                    ApiResult.Success(tracks)
                }
            } catch (t: Throwable) {
                ApiResult.Error("每日推荐加载失败：${t.localizedMessage ?: "网络异常"}")
            }
        }

    suspend fun fetchUserPlaylists(uid: Long): ApiResult<List<OnlinePlaylistCard>> =
        withContext(Dispatchers.IO) {
            if (uid <= 0L) return@withContext ApiResult.Success(emptyList())
            ensureSessionCookie()
            try {
                val json = JSONObject(api.getUserPlaylists(uid = uid, limit = 50).string())
                val arr = json.optJSONArray("playlist") ?: JSONArray()
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val creator = obj.optJSONObject("creator")?.optString("nickname").orEmpty()
                        add(
                            OnlinePlaylistCard(
                                id = obj.optLong("id"),
                                name = obj.optString("name"),
                                coverUrl = normalizeImageUrl(obj.optString("coverImgUrl"), 400),
                                playCount = obj.optLong("playCount"),
                                trackCount = obj.optInt("trackCount"),
                                creatorName = creator,
                                description = obj.optString("description").orEmpty()
                            )
                        )
                    }
                }
                ApiResult.Success(list)
            } catch (t: Throwable) {
                ApiResult.Error("我的网易云歌单同步失败")
            }
        }

    suspend fun fetchHotSearch(): ApiResult<List<HotSearchItem>> = withContext(Dispatchers.IO) {
        ensureSessionCookie()
        try {
            val json = JSONObject(api.getHotSearchDetail().string())
            val arr = json.optJSONArray("data") ?: JSONArray()
            val items = buildList {
                for (i in 0 until minOf(arr.length(), 20)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val word = obj.optString("searchWord")
                    if (word.isNotBlank()) {
                        add(
                            HotSearchItem(
                                searchWord = word,
                                score = obj.optLong("score"),
                                content = obj.optString("content"),
                                iconType = obj.optInt("iconType")
                            )
                        )
                    }
                }
            }
            ApiResult.Success(items)
        } catch (t: Throwable) {
            ApiResult.Error("热搜加载失败")
        }
    }

    suspend fun searchSongsForScene(
        keyword: String,
        sceneLabel: String,
        limit: Int = 25
    ): ApiResult<List<TrackEntity>> = withContext(Dispatchers.IO) {
        val clean = keyword.trim()
        if (clean.isEmpty()) return@withContext ApiResult.Success(emptyList())
        ensureSessionCookie()
        try {
            val songsRaw = JSONObject(api.cloudSearch(keywords = clean, type = 1, limit = limit).string())
            val songArr = songsRaw.optJSONObject("result")?.optJSONArray("songs") ?: JSONArray()
            val songs = parseModernSongsArray(songArr, moodTag = sceneLabel)
            ApiResult.Success(songs)
        } catch (t: Throwable) {
            ApiResult.Error(t.message ?: "场景歌单加载失败")
        }
    }

    suspend fun searchAll(keyword: String): ApiResult<SearchResultsBundle> =
        withContext(Dispatchers.IO) {
            val clean = keyword.trim()
            if (clean.isEmpty()) return@withContext ApiResult.Success(SearchResultsBundle())
            ensureSessionCookie()
            try {
                val songsRaw = JSONObject(api.cloudSearch(keywords = clean, type = 1, limit = 30).string())
                val songArr = songsRaw.optJSONObject("result")?.optJSONArray("songs") ?: JSONArray()
                val songs = parseModernSongsArray(songArr, moodTag = "在线检索")

                val playlists = try {
                    val plRaw = JSONObject(api.cloudSearch(keywords = clean, type = 1000, limit = 16).string())
                    val plArr = plRaw.optJSONObject("result")?.optJSONArray("playlists") ?: JSONArray()
                    buildList {
                        for (i in 0 until plArr.length()) {
                            val obj = plArr.optJSONObject(i) ?: continue
                            add(
                                OnlinePlaylistCard(
                                    id = obj.optLong("id"),
                                    name = obj.optString("name"),
                                    coverUrl = normalizeImageUrl(obj.optString("coverImgUrl"), 400),
                                    playCount = obj.optLong("playCount"),
                                    trackCount = obj.optInt("trackCount"),
                                    creatorName = obj.optJSONObject("creator")?.optString("nickname").orEmpty(),
                                    description = obj.optString("description")
                                )
                            )
                        }
                    }
                } catch (_: Throwable) {
                    emptyList()
                }

                val albums = try {
                    val alRaw = JSONObject(api.cloudSearch(keywords = clean, type = 10, limit = 16).string())
                    val alArr = alRaw.optJSONObject("result")?.optJSONArray("albums") ?: JSONArray()
                    buildList {
                        for (i in 0 until alArr.length()) {
                            val obj = alArr.optJSONObject(i) ?: continue
                            val artist = obj.optJSONObject("artist")?.optString("name")
                                ?.takeIf { it.isNotBlank() }
                                ?: extractArtistsString(obj.optJSONArray("artists"))
                            add(
                                OnlineAlbumSummary(
                                    id = obj.optLong("id"),
                                    name = obj.optString("name"),
                                    artistName = artist.ifBlank { "未知艺人" },
                                    coverUrl = normalizeImageUrl(obj.optString("picUrl"), 400),
                                    publishTime = obj.optLong("publishTime"),
                                    trackCount = obj.optInt("size")
                                )
                            )
                        }
                    }
                } catch (_: Throwable) {
                    emptyList()
                }

                ApiResult.Success(
                    SearchResultsBundle(
                        songs = songs,
                        playlists = playlists,
                        albums = albums
                    )
                )
            } catch (t: Throwable) {
                ApiResult.Error("搜索失败：${t.localizedMessage ?: "请检查网络"}")
            }
        }

    suspend fun fetchPlaylistDetail(playlistId: Long): ApiResult<OnlineCollectionDetail> =
        withContext(Dispatchers.IO) {
            ensureSessionCookie()
            try {
                val detailJson = JSONObject(api.getPlaylistDetail(playlistId).string())
                val pl = detailJson.optJSONObject("playlist")
                    ?: return@withContext ApiResult.Error("歌单不存在或无权访问")

                val title = pl.optString("name", "在线歌单")
                val cover = normalizeImageUrl(pl.optString("coverImgUrl"), 640)
                val desc = pl.optString("description").takeIf { it != "null" }.orEmpty()
                val creator = pl.optJSONObject("creator")?.optString("nickname").orEmpty()
                val trackCount = pl.optInt("trackCount")

                // Prefer /playlist/track/all so we get up to 60 full songs even for unauthenticated users
                val tracks = try {
                    val allTracksJson = JSONObject(api.getPlaylistTracks(playlistId, limit = 60).string())
                    val songsArr = allTracksJson.optJSONArray("songs") ?: JSONArray()
                    val parsed = parseModernSongsArray(songsArr, moodTag = title.take(6))
                    if (parsed.isNotEmpty()) parsed else parseModernSongsArray(pl.optJSONArray("tracks") ?: JSONArray(), moodTag = title.take(6))
                } catch (_: Throwable) {
                    parseModernSongsArray(pl.optJSONArray("tracks") ?: JSONArray(), moodTag = title.take(6))
                }

                ApiResult.Success(
                    OnlineCollectionDetail(
                        id = "online_pl_$playlistId",
                        title = title,
                        subtitle = buildString {
                            if (creator.isNotBlank()) append("by $creator · ")
                            append("${tracks.size.coerceAtLeast(trackCount)} 首")
                        },
                        coverUrl = cover,
                        description = desc,
                        badge = "在线歌单",
                        tracks = tracks
                    )
                )
            } catch (t: Throwable) {
                ApiResult.Error("歌单详情加载失败：${t.localizedMessage ?: "网络异常"}")
            }
        }

    suspend fun fetchAlbumDetail(albumId: Long): ApiResult<OnlineCollectionDetail> =
        withContext(Dispatchers.IO) {
            ensureSessionCookie()
            try {
                val json = JSONObject(api.getAlbumDetail(albumId).string())
                val albumObj = json.optJSONObject("album")
                    ?: return@withContext ApiResult.Error("专辑不存在")
                val title = albumObj.optString("name", "在线专辑")
                val artist = albumObj.optJSONObject("artist")?.optString("name").orEmpty()
                val cover = normalizeImageUrl(albumObj.optString("picUrl"), 640)
                val desc = albumObj.optString("description").takeIf { it != "null" }.orEmpty()
                val songsArr = json.optJSONArray("songs") ?: JSONArray()
                val tracks = parseModernSongsArray(songsArr, moodTag = "精选专辑", fallbackCover = cover)

                ApiResult.Success(
                    OnlineCollectionDetail(
                        id = "online_al_$albumId",
                        title = title,
                        subtitle = "${artist.ifBlank { "未知艺人" }} · ${tracks.size} 首",
                        coverUrl = cover,
                        description = desc,
                        badge = "在线专辑",
                        tracks = tracks
                    )
                )
            } catch (t: Throwable) {
                ApiResult.Error("专辑详情加载失败：${t.localizedMessage ?: "网络异常"}")
            }
        }

    suspend fun fetchSimilarSongs(songId: Long): List<TrackEntity> = withContext(Dispatchers.IO) {
        ensureSessionCookie()
        try {
            val json = JSONObject(api.getSimilarSongs(songId).string())
            val arr = json.optJSONArray("songs") ?: JSONArray()
            val localMap = dao.getAllLocalTracks().associateBy { it.id }
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val pic = obj.optJSONObject("album")?.optString("picUrl").orEmpty()
                    add(mergeWithSavedState(parseLegacySongObject(obj, pic, moodTag = "相似漫游"), localMap))
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /**
     * Resolves an online track's playable stream URL with automatic quality fallback chain
     * (hires -> lossless -> exhigh -> standard) and 12-minute TTL in-memory cache.
     */
    suspend fun resolveSongUrl(
        songId: Long,
        preferredQuality: OnlineAudioQuality
    ): ApiResult<ResolvedStreamInfo> = withContext(Dispatchers.IO) {
        ensureSessionCookie()
        val cacheKey = "${songId}_${preferredQuality.level}"
        urlCache[cacheKey]?.takeIf { !it.isExpired() }?.let { cached ->
            return@withContext ApiResult.Success(cached)
        }

        val fallbackLadder = when (preferredQuality) {
            OnlineAudioQuality.HIRES -> listOf("hires", "lossless", "exhigh", "standard")
            OnlineAudioQuality.LOSSLESS -> listOf("lossless", "exhigh", "standard")
            OnlineAudioQuality.EXHIGH -> listOf("exhigh", "standard")
            OnlineAudioQuality.STANDARD -> listOf("standard", "exhigh")
        }

        var bestTrial: ResolvedStreamInfo? = null
        var lastError = "暂无可用音源"

        for (level in fallbackLadder) {
            try {
                val raw = api.getSongUrlV1(id = songId.toString(), level = level, unblock = true).string()
                val json = JSONObject(raw)
                val dataArr = json.optJSONArray("data") ?: continue
                val entry = dataArr.optJSONObject(0) ?: continue
                val url = entry.optString("url").takeIf { it.isNotBlank() && it != "null" } ?: continue
                val actualLevel = entry.optString("level").ifBlank { level }
                val br = (entry.optInt("br", 320_000) / 1000).coerceAtLeast(128)
                val type = entry.optString("type").ifBlank { if (actualLevel == "lossless" || actualLevel == "hires") "flac" else "mp3" }.uppercase()
                val size = entry.optLong("size", 0L)
                val trialObj = entry.optJSONObject("freeTrialInfo")
                val isTrial = trialObj != null && trialObj.optLong("end", 0L) > 0L

                val resolved = ResolvedStreamInfo(
                    songId = songId,
                    url = url,
                    level = actualLevel,
                    bitrateKbps = br,
                    format = type,
                    sizeBytes = size,
                    isTrial = isTrial
                )

                if (!isTrial) {
                    urlCache[cacheKey] = resolved
                    return@withContext ApiResult.Success(resolved)
                } else if (bestTrial == null) {
                    bestTrial = resolved
                }
            } catch (t: Throwable) {
                lastError = t.localizedMessage ?: "获取音频流失败"
            }
        }

        if (bestTrial != null) {
            urlCache[cacheKey] = bestTrial
            ApiResult.Success(bestTrial)
        } else {
            ApiResult.Error(lastError)
        }
    }

    suspend fun fetchLyric(songId: Long): String? = withContext(Dispatchers.IO) {
        lyricCache[songId]?.let { return@withContext it }
        ensureSessionCookie()
        try {
            val json = JSONObject(api.getLyric(songId).string())
            val lrc = json.optJSONObject("lrc")?.optString("lyric")
                ?.takeIf { it.isNotBlank() && it != "null" }
            if (!lrc.isNullOrBlank()) {
                lyricCache[songId] = lrc
                dao.updateTrackLrc("online_$songId", lrc)
            }
            lrc
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Downloads an online track directly to Android public `Music/汽泡音乐/` via MediaStore
     * (zero storage permissions required on Android 10+/API 29+), making it immediately visible
     * inside Qipao Music AND in other local Android music players.
     */
    suspend fun downloadTrackToMediaStore(
        track: TrackEntity,
        preferredQuality: OnlineAudioQuality,
        onProgress: (Float) -> Unit
    ): ApiResult<TrackEntity> = withContext(Dispatchers.IO) {
        val onlineId = track.onlineId
            ?: return@withContext ApiResult.Error("该曲目已在本地曲库中")

        val streamResult = resolveSongUrl(onlineId, preferredQuality)
        val stream = when (streamResult) {
            is ApiResult.Success -> streamResult.data
            is ApiResult.Error -> return@withContext ApiResult.Error("无法解析下载地址：${streamResult.message}")
        }

        val lyricText = track.lrcContent?.takeIf { it.isNotBlank() } ?: fetchLyric(onlineId)

        val ext = when {
            stream.format.contains("FLAC", true) || stream.url.contains(".flac", true) -> "flac"
            stream.format.contains("M4A", true) || stream.url.contains(".m4a", true) -> "m4a"
            stream.format.contains("WAV", true) -> "wav"
            else -> "mp3"
        }
        val mimeType = when (ext) {
            "flac" -> "audio/flac"
            "m4a" -> "audio/mp4"
            "wav" -> "audio/wav"
            else -> "audio/mpeg"
        }

        val safeBaseName = sanitizeFileName("${track.artist} - ${track.title}")
        val displayName = "$safeBaseName.$ext"

        try {
            val request = Request.Builder()
                .url(stream.url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36"
                )
                .build()

            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext ApiResult.Error("音频下载失败 (HTTP ${response.code})")
                }
                val body = response.body ?: return@withContext ApiResult.Error("音频流为空")
                val totalBytes = body.contentLength().coerceAtLeast(stream.sizeBytes)

                val savedUriString: String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                        put(MediaStore.Audio.Media.TITLE, track.title)
                        put(MediaStore.Audio.Media.ARTIST, track.artist)
                        put(MediaStore.Audio.Media.ALBUM, track.album)
                        put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                        put(MediaStore.Audio.Media.IS_MUSIC, 1)
                        put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/汽泡音乐")
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val itemUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext ApiResult.Error("无法在系统音乐目录创建文件")

                    try {
                        resolver.openOutputStream(itemUri)?.use { out ->
                            copyWithProgress(body.byteStream(), out, totalBytes, onProgress)
                        } ?: throw IllegalStateException("输出流打开失败")

                        val completeValues = ContentValues().apply {
                            put(MediaStore.Audio.Media.IS_PENDING, 0)
                        }
                        resolver.update(itemUri, completeValues, null, null)
                        itemUri.toString()
                    } catch (e: Throwable) {
                        resolver.delete(itemUri, null, null)
                        throw e
                    }
                } else {
                    val dir = File(
                        context.getExternalFilesDir(Environment.DIRECTORY_MUSIC),
                        "汽泡音乐"
                    ).apply { mkdirs() }
                    val outFile = File(dir, displayName)
                    FileOutputStream(outFile).use { out ->
                        copyWithProgress(body.byteStream(), out, totalBytes, onProgress)
                    }
                    Uri.fromFile(outFile).toString()
                }

                // Extract real dynamic colors from cover URL if available
                val coverColors = extractColorsFromRemoteCover(track.coverUrl)
                    ?: Triple(track.primaryColor, track.secondaryColor, track.accentColor)

                val formatBadge = when {
                    ext == "flac" -> "FLAC · 已下载"
                    stream.bitrateKbps >= 300 -> "极高 · ${stream.bitrateKbps}k"
                    else -> "${ext.uppercase()} · ${stream.bitrateKbps}k"
                }

                val existing = dao.getTrackById(track.id)
                val updatedTrack = (existing ?: track).copy(
                    uriString = savedUriString,
                    localCachePath = savedUriString,
                    isDownloaded = true,
                    formatBadge = formatBadge,
                    bitrateKbps = stream.bitrateKbps,
                    lrcContent = lyricText ?: existing?.lrcContent,
                    primaryColor = coverColors.first,
                    secondaryColor = coverColors.second,
                    accentColor = coverColors.third,
                    addedAt = System.currentTimeMillis()
                )
                dao.insertTrack(updatedTrack)
                onProgress(1f)
                ApiResult.Success(updatedTrack)
            }
        } catch (t: Throwable) {
            ApiResult.Error("离线下载失败：${t.localizedMessage ?: "写入中断"}")
        }
    }

    private fun copyWithProgress(
        input: java.io.InputStream,
        output: java.io.OutputStream,
        totalBytes: Long,
        onProgress: (Float) -> Unit
    ) {
        val buffer = ByteArray(16 * 1024)
        var downloaded = 0L
        var lastEmit = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            downloaded += read
            val now = System.currentTimeMillis()
            if (totalBytes > 0L && now - lastEmit > 120L) {
                lastEmit = now
                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0.02f, 0.98f))
            }
        }
        output.flush()
    }

    private fun extractColorsFromRemoteCover(url: String?): Triple<Int, Int, Int>? {
        if (url.isNullOrBlank()) return null
        return try {
            val req = Request.Builder().url(url).build()
            downloadClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                val palette = Palette.from(bmp).maximumColorCount(16).generate()
                val colors = Triple(
                    palette.getDarkVibrantColor(0xFF10203B.toInt()),
                    palette.getDarkMutedColor(0xFF181C30.toInt()),
                    palette.getVibrantColor(palette.getLightVibrantColor(0xFF47F2D9.toInt()))
                )
                bmp.recycle()
                colors
            }
        } catch (_: Throwable) {
            null
        }
    }

    private suspend fun parseModernSongsArray(
        arr: JSONArray,
        moodTag: String,
        fallbackCover: String = ""
    ): List<TrackEntity> {
        val savedMap = mutableMapOf<String, TrackEntity>()
        val results = mutableListOf<TrackEntity>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optLong("id", 0L)
            if (id <= 0L) continue
            val trackId = "online_$id"
            val saved = savedMap.getOrPut(trackId) {
                dao.getTrackById(trackId) ?: EMPTY_MARKER
            }.takeIf { it !== EMPTY_MARKER }

            val title = obj.optString("name", "未知单曲")
            val artists = extractArtistsString(obj.optJSONArray("ar"))
                .ifBlank { extractArtistsString(obj.optJSONArray("artists")) }
                .ifBlank { "未知艺人" }
            val al = obj.optJSONObject("al") ?: obj.optJSONObject("album")
            val albumName = al?.optString("name").orEmpty().ifBlank { "在线精选" }
            val rawCover = al?.optString("picUrl").orEmpty().ifBlank { fallbackCover }
            val coverUrl = normalizeImageUrl(rawCover, 640)
            val durationMs = obj.optLong("dt", obj.optLong("duration", 210_000L)).coerceAtLeast(1000L)
            val hasSq = obj.optJSONObject("sq") != null
            val hasHr = obj.optJSONObject("hr") != null
            val badge = when {
                saved?.isDownloaded == true -> saved.formatBadge
                hasHr -> "Hi-Res · 在线"
                hasSq -> "SQ 无损 · 在线"
                else -> "极高 · 在线"
            }
            val colors = paletteForSeed("$id-$title")

            results.add(
                TrackEntity(
                    id = trackId,
                    uriString = saved?.localCachePath?.takeIf { saved.isDownloaded } ?: "qipao://online/$id",
                    title = title,
                    artist = artists,
                    album = albumName,
                    moodTag = moodTag,
                    durationMs = durationMs,
                    artworkPath = saved?.artworkPath,
                    bundledArtworkRes = null,
                    formatBadge = badge,
                    sampleRateHz = if (hasHr) 96000 else 44100,
                    bitrateKbps = if (hasSq || hasHr) 980 else 320,
                    lrcContent = saved?.lrcContent,
                    primaryColor = saved?.primaryColor ?: colors.first,
                    secondaryColor = saved?.secondaryColor ?: colors.second,
                    accentColor = saved?.accentColor ?: colors.third,
                    isFavorite = saved?.isFavorite ?: false,
                    isBuiltIn = false,
                    playCount = saved?.playCount ?: 0,
                    lastPlayedAt = saved?.lastPlayedAt ?: 0L,
                    addedAt = saved?.addedAt ?: System.currentTimeMillis(),
                    sourceType = TrackSource.ONLINE,
                    onlineId = id,
                    coverUrl = coverUrl.ifBlank { saved?.coverUrl },
                    localCachePath = saved?.localCachePath,
                    isDownloaded = saved?.isDownloaded ?: false
                )
            )
        }
        return results
    }

    private fun parseLegacySongObject(
        song: JSONObject,
        picUrl: String,
        moodTag: String
    ): TrackEntity {
        val id = song.optLong("id", 0L)
        val title = song.optString("name", "未知单曲")
        val artists = extractArtistsString(song.optJSONArray("artists")).ifBlank { "未知艺人" }
        val albumName = song.optJSONObject("album")?.optString("name").orEmpty().ifBlank { "新歌首发" }
        val durationMs = song.optLong("duration", 210_000L).coerceAtLeast(1000L)
        val cover = normalizeImageUrl(
            picUrl.ifBlank { song.optJSONObject("album")?.optString("picUrl").orEmpty() },
            640
        )
        val hasSq = song.optJSONObject("sqMusic") != null
        val colors = paletteForSeed("$id-$title")
        return TrackEntity(
            id = "online_$id",
            uriString = "qipao://online/$id",
            title = title,
            artist = artists,
            album = albumName,
            moodTag = moodTag,
            durationMs = durationMs,
            artworkPath = null,
            bundledArtworkRes = null,
            formatBadge = if (hasSq) "SQ 无损 · 在线" else "极高 · 在线",
            sampleRateHz = 44100,
            bitrateKbps = if (hasSq) 960 else 320,
            lrcContent = null,
            primaryColor = colors.first,
            secondaryColor = colors.second,
            accentColor = colors.third,
            isFavorite = false,
            isBuiltIn = false,
            sourceType = TrackSource.ONLINE,
            onlineId = id,
            coverUrl = cover
        )
    }

    private suspend fun mergeWithSavedState(
        parsed: TrackEntity,
        unusedLocalMap: Map<String, TrackEntity>
    ): TrackEntity {
        val saved = dao.getTrackById(parsed.id) ?: return parsed
        return parsed.copy(
            uriString = saved.localCachePath?.takeIf { saved.isDownloaded } ?: parsed.uriString,
            localCachePath = saved.localCachePath,
            isDownloaded = saved.isDownloaded,
            formatBadge = if (saved.isDownloaded) saved.formatBadge else parsed.formatBadge,
            lrcContent = saved.lrcContent ?: parsed.lrcContent,
            isFavorite = saved.isFavorite,
            playCount = saved.playCount,
            lastPlayedAt = saved.lastPlayedAt,
            primaryColor = saved.primaryColor,
            secondaryColor = saved.secondaryColor,
            accentColor = saved.accentColor
        )
    }

    private fun extractArtistsString(arr: JSONArray?): String {
        if (arr == null || arr.length() == 0) return ""
        return buildList {
            for (i in 0 until arr.length()) {
                val name = arr.optJSONObject(i)?.optString("name").orEmpty().trim()
                if (name.isNotEmpty()) add(name)
            }
        }.joinToString(" / ")
    }

    private fun normalizeImageUrl(raw: String, size: Int = 500): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed == "null") return ""
        val httpsUrl = if (trimmed.startsWith("http://")) {
            "https://" + trimmed.removePrefix("http://")
        } else {
            trimmed
        }
        return if (httpsUrl.contains("param=")) httpsUrl else "$httpsUrl?param=${size}y$size"
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("""[\\/:*?"<>|]"""), "_")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(80)
            .ifBlank { "qipao_track_${System.currentTimeMillis()}" }
    }

    private fun paletteForSeed(seed: String): Triple<Int, Int, Int> {
        val palettes = listOf(
            Triple(0xFF0E294B.toInt(), 0xFF1D4E68.toInt(), 0xFF47F2D9.toInt()),
            Triple(0xFF3E1D3F.toInt(), 0xFF6B2D5C.toInt(), 0xFFFF7EB6.toInt()),
            Triple(0xFF14362B.toInt(), 0xFF235D4B.toInt(), 0xFF5CF2B8.toInt()),
            Triple(0xFF452414.toInt(), 0xFF7A411B.toInt(), 0xFFFFBE6B.toInt()),
            Triple(0xFF1C1F4A.toInt(), 0xFF3C2A78.toInt(), 0xFF9C84FF.toInt()),
            Triple(0xFF1F2B47.toInt(), 0xFF2E496E.toInt(), 0xFF6AD5FF.toInt())
        )
        return palettes[(seed.hashCode() and Int.MAX_VALUE) % palettes.size]
    }

    companion object {
        private val EMPTY_MARKER = TrackEntity(
            id = "__empty__",
            uriString = "",
            title = "",
            artist = "",
            album = "",
            moodTag = "",
            durationMs = 0L,
            artworkPath = null,
            bundledArtworkRes = null,
            formatBadge = "",
            lrcContent = null,
            primaryColor = 0,
            secondaryColor = 0,
            accentColor = 0
        )
    }
}
