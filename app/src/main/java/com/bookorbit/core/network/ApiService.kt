package com.bookorbit.core.network

import com.bookorbit.core.model.AppInfo
import com.bookorbit.core.model.AudioProgress
import com.bookorbit.core.model.AudiobookManifest
import com.bookorbit.core.model.AudiobookPlaybackState
import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.model.AuthorsPage
import com.bookorbit.core.model.BookDetail
import com.bookorbit.core.model.BookDockBulkCounts
import com.bookorbit.core.model.BookDockFile
import com.bookorbit.core.model.BookDockFilesPage
import com.bookorbit.core.model.BookDockFinalizeResult
import com.bookorbit.core.model.BookDockSelection
import com.bookorbit.core.model.BookDockSummary
import com.bookorbit.core.model.BookQuery
import com.bookorbit.core.model.BookRecommendation
import com.bookorbit.core.model.BooksPage
import com.bookorbit.core.model.Collection
import com.bookorbit.core.model.CollectionBookIds
import com.bookorbit.core.model.CollectionWithMembership
import com.bookorbit.core.model.DashboardWidgetList
import com.bookorbit.core.model.DashboardWidgetRequest
import com.bookorbit.core.model.FileProgress
import com.bookorbit.core.model.FinalizeRequest
import com.bookorbit.core.model.Library
import com.bookorbit.core.model.LoginRequest
import com.bookorbit.core.model.LoginResponse
import com.bookorbit.core.model.NamedResult
import com.bookorbit.core.model.OidcCallbackRequest
import com.bookorbit.core.model.OidcCallbackResponse
import com.bookorbit.core.model.OidcProviderPublic
import com.bookorbit.core.model.OidcStateResponse
import com.bookorbit.core.model.PutAudiobookPlaybackState
import com.bookorbit.core.model.ReadingProgressList
import com.bookorbit.core.model.ReadingProgressWrites
import com.bookorbit.core.model.SaveAudioProgress
import com.bookorbit.core.model.SaveFileProgress
import com.bookorbit.core.model.SearchResult
import com.bookorbit.core.model.SeriesBooksPage
import com.bookorbit.core.model.SeriesPage
import com.bookorbit.core.model.SetRatingRequest
import com.bookorbit.core.model.SetReadStatusRequest
import com.bookorbit.core.model.SetTargetRequest
import com.bookorbit.core.model.SmartScope
import com.bookorbit.core.model.UpdateBookDockFileRequest
import com.bookorbit.core.model.UserBookStatus
import com.bookorbit.feature.sources.*
import kotlinx.serialization.json.JsonElement
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * Retrofit surface for the BookOrbit server. Paths are relative and DO NOT carry the `/api/v1`
 * prefix or a host — [BaseUrlInterceptor] prepends the live server URL + `api/v1` at request time.
 * Endpoints mirror the server's `/api/v1` REST surface one-to-one.
 */
interface ApiService {
    @GET("genres")
    suspend fun searchBrowseGenres(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 30,
        @Query("sort") sort: String = "bookCount",
        @Query("order") order: String = "desc",
    ): com.bookorbit.feature.search.SearchGenrePage

    @POST("genres/{id}/books/query")
    suspend fun searchGenreBooks(@Path("id") id: Int, @Body query: BookQuery): BooksPage

    @PATCH("books/{id}/personal-rating")
    suspend fun setPersonalRating(
        @Path("id") id: Int,
        @Body body: com.bookorbit.core.model.PersonalRatingRequest,
    ): BookDetail

    @HTTP(method = "DELETE", path = "books", hasBody = true)
    suspend fun deleteLibraryBooks(@Body body: com.bookorbit.core.model.CollectionBookIds)

    @GET("email/recipients")
    suspend fun bookEmailRecipients(): List<com.bookorbit.feature.bookdetail.BookEmailRecipient>

    @POST("email/send")
    suspend fun sendBookEmail(
        @Body body: com.bookorbit.feature.bookdetail.SendBookEmail
    ): com.bookorbit.feature.bookdetail.BookEmailAccepted

    @GET("metadata-fetch/providers")
    suspend fun requestMetadataProviders():
        List<com.bookorbit.feature.requests.RequestMetadataProvider>

    @POST("book-requests/availability")
    suspend fun checkRequestAvailability(
        @Body body: com.bookorbit.feature.requests.CheckRequestAvailability
    ): List<com.bookorbit.feature.requests.RequestAvailability>

    @GET("book-requests")
    suspend fun bookRequests(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("q") query: String? = null,
        @Query("view") view: String? = null,
        @Query("mediaKind") mediaKind: String? = null,
    ): com.bookorbit.feature.requests.BookRequestPage

    @POST("book-requests")
    suspend fun submitBookRequest(
        @Body body: com.bookorbit.feature.requests.SubmitBookRequest
    ): com.bookorbit.feature.requests.BookRequestResult

    @GET("admin/book-requests")
    suspend fun requestQueue(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("q") query: String?,
        @Query("view") view: String?,
        @Query("mediaKind") mediaKind: String?,
    ): com.bookorbit.feature.requests.BookRequestPage

    @POST("admin/book-requests/{id}/approve")
    suspend fun approveRequest(
        @Path("id") id: Int,
        @Body body: com.bookorbit.feature.requests.DecideBookRequest,
    ): com.bookorbit.feature.requests.BookRequestItem

    @POST("admin/book-requests/{id}/reject")
    suspend fun rejectRequest(
        @Path("id") id: Int,
        @Body body: com.bookorbit.feature.requests.DecideBookRequest,
    ): com.bookorbit.feature.requests.BookRequestItem

    @GET("book-requests/{id}")
    suspend fun bookRequest(@Path("id") id: Int): com.bookorbit.feature.requests.BookRequestItem

    @POST("book-requests/{id}/dismiss")
    suspend fun hideBookRequest(@Path("id") id: Int): com.bookorbit.feature.requests.BookRequestItem

    @POST("book-requests/{id}/restore")
    suspend fun restoreBookRequest(
        @Path("id") id: Int
    ): com.bookorbit.feature.requests.BookRequestItem

    @POST("book-requests/{id}/cancel")
    suspend fun cancelBookRequest(
        @Path("id") id: Int,
        @Body body: com.bookorbit.feature.requests.CancelBookRequest,
    ): com.bookorbit.feature.requests.BookRequestItem

    @GET("tts/voices") suspend fun speechVoices(): List<com.bookorbit.core.model.ServerVoice>

    @Streaming
    @POST("tts/synthesize")
    suspend fun synthesizeSpeech(@Body body: com.bookorbit.core.model.SpeechRequest): ResponseBody

    @Streaming
    @POST("tts/preview")
    suspend fun previewSpeech(
        @Body body: com.bookorbit.core.model.VoicePreviewRequest
    ): ResponseBody

    @GET("achievements")
    suspend fun achievements(
        @Header("Accept-Language") locale: String
    ): com.bookorbit.core.model.AchievementCatalogue

    @GET("user-statistics/completion-timeline")
    suspend fun completionMonths(
        @Query("days") days: Int
    ): List<com.bookorbit.core.model.ReadingCompletionMonth>

    @POST("book-sources/serialization/read")
    suspend fun acknowledgeSerialization(
        @Body body: com.bookorbit.core.model.SerializationRead
    ): List<com.bookorbit.core.model.SerializationBadge>

    @POST("book-sources/serialization/query")
    suspend fun serializationBadges(
        @Body body: com.bookorbit.core.model.SerializationQuery
    ): List<com.bookorbit.core.model.SerializationBadge>

    @GET("books/{id}/follow")
    suspend fun bookFollow(@Path("id") id: Int): com.bookorbit.core.model.BookFollowResponse

    @PUT("books/{id}/follow")
    suspend fun saveBookFollow(
        @Path("id") id: Int,
        @Body body: kotlinx.serialization.json.JsonObject,
    ): com.bookorbit.core.model.BookFollowResponse

    @POST("books/{id}/follow/jobs")
    suspend fun enqueueBookFollow(
        @Path("id") id: Int,
        @Body body: com.bookorbit.core.model.BookFollowOperation,
    ): kotlinx.serialization.json.JsonObject

    @GET("reader/defaults")
    suspend fun readerDefaults(): Map<String, kotlinx.serialization.json.JsonObject>

    @GET("reader/preferences/{id}")
    suspend fun readerPreference(
        @Path("id") id: Int
    ): com.bookorbit.feature.reader.ReaderPreferenceResponse

    @PATCH("reader/defaults/epub")
    suspend fun patchReaderDefault(@Body patch: com.bookorbit.feature.reader.ReaderPreferencePatch)

    @PATCH("reader/preferences/{id}")
    suspend fun patchReaderPreference(
        @Path("id") id: Int,
        @Body patch: com.bookorbit.feature.reader.ReaderPreferencePatch,
    )

    @DELETE("reader/preferences/{id}") suspend fun deleteReaderPreference(@Path("id") id: Int)

    @PATCH("users/me/reader-storage-mode")
    suspend fun readerStorageMode(@Body body: kotlinx.serialization.json.JsonObject)

    @GET("book-requests/default-destinations")
    suspend fun sourceDestinations(): Map<String, SourceDestination>

    @GET("book-sources/status") suspend fun sourceStatus(): SourceStatus

    @GET("book-sources/jobs")
    suspend fun sourceJobs(@Query("cursor") cursor: Int? = null): SourceJobsPage

    @POST("libraries/{id}/sources/{source}")
    suspend fun acquireSource(
        @Path("id") libraryId: Int,
        @Path("source") source: String,
        @Body body: SourceAcquisition,
    ): SourceJob

    @POST("imports/check")
    suspend fun checkImports(@Body body: ImportCheck): List<ImportCheckResult>

    @GET("imports/reviews/{id}") suspend fun importReview(@Path("id") id: String): ImportReview

    @POST("imports/reviews/{id}/resolve")
    suspend fun resolveImport(
        @Path("id") id: String,
        @Body body: ImportResolution,
    ): kotlinx.serialization.json.JsonObject

    @GET("imports/files/{id}/version")
    suspend fun importFileVersion(@Path("id") id: Int): FileVersion

    @POST("book-sources/jobs/{id}/cancel")
    suspend fun cancelSourceJob(@Path("id") id: Int): SourceJob

    @POST("book-sources/jobs/{id}/retry") suspend fun retrySourceJob(@Path("id") id: Int): SourceJob

    @POST("book-sources/jobs/bulk")
    suspend fun bulkSourceJobs(@Body body: SourceBulkRequest): SourceBulkResult

    @POST("book-sources/jobs/bulk-books")
    suspend fun bulkSourceBooks(@Body body: SourceBulkRequest): SourceBulkResult

    @DELETE("book-sources/jobs/{id}") suspend fun deleteSourceJob(@Path("id") id: Int): SourceJob

    @GET("books/{bookId}/comments")
    suspend fun getBookComments(
        @Path("bookId") bookId: Int,
        @Query("scope") scope: String? = null,
        @Query("bookFileId") bookFileId: Int? = null,
        @Query("chapterHref") chapterHref: String? = null,
        @Query("cfi") cfi: String? = null,
        @Query("threadId") threadId: Int? = null,
        @Query("before") before: Int? = null,
    ): com.bookorbit.core.model.BookCommentPage

    @POST("books/{bookId}/comments")
    suspend fun createBookComment(
        @Path("bookId") bookId: Int,
        @Body body: com.bookorbit.core.model.CreateBookComment,
    ): com.bookorbit.core.model.BookComment

    @DELETE("books/{bookId}/comments/{id}/{action}")
    suspend fun deleteBookComment(
        @Path("bookId") bookId: Int,
        @Path("id") id: Int,
        @Path("action") action: String = "own",
    )

    // --- Auth ---
    @POST("auth/login") suspend fun login(@Body body: LoginRequest): LoginResponse

    @POST("auth/logout") suspend fun logout()

    @GET("auth/me") suspend fun getMe(): AuthUser

    @PATCH("users/me/settings")
    suspend fun updateHomeSettings(@Body body: kotlinx.serialization.json.JsonObject): AuthUser

    @GET("auth/setup-status") suspend fun getSetupStatus(): com.bookorbit.core.model.SetupStatus

    @GET("app-settings/oidc/providers/public")
    suspend fun getPublicOidcProviders(): List<OidcProviderPublic>

    @POST("auth/oidc/{slug}/state")
    suspend fun generateOidcState(@Path("slug") slug: String): OidcStateResponse

    @POST("auth/oidc/callback")
    suspend fun oidcCallback(@Body body: OidcCallbackRequest): OidcCallbackResponse

    // --- Books ---
    @GET("books/search")
    suspend fun searchBooks(
        @Query("q") q: String,
        @Query("limit") limit: Int = 20,
    ): List<SearchResult>

    @POST("books/query") suspend fun queryBooks(@Body query: BookQuery): BooksPage

    @GET("books/{id}") suspend fun getBookDetail(@Path("id") id: Int): BookDetail

    @PATCH("books/{id}/metadata")
    suspend fun editBookMetadata(
        @Path("id") id: Int,
        @Body body: kotlinx.serialization.json.JsonObject,
    ): BookDetail

    @POST("books/{id}/refresh-metadata")
    suspend fun refreshBookMetadata(@Path("id") id: Int): BookDetail

    @PATCH("books/{id}/status")
    suspend fun setReadStatus(@Path("id") id: Int, @Body body: SetReadStatusRequest): UserBookStatus

    @POST("books/bulk-set-rating") suspend fun setRating(@Body body: SetRatingRequest)

    @GET("books/{id}/recommendations")
    suspend fun getRecommendations(@Path("id") id: Int): List<BookRecommendation>

    @GET("books/{id}/author-books")
    suspend fun getAuthorBooksForBook(@Path("id") id: Int): List<BookRecommendation>

    @GET("books/{id}/series-books")
    suspend fun getSeriesBooksForBook(@Path("id") id: Int): List<BookRecommendation>

    @GET("reading-progress")
    suspend fun getReadingProgress(@Query("fileId") fileId: Int): ReadingProgressList

    @PUT("reading-progress") suspend fun putReadingProgress(@Body body: ReadingProgressWrites)

    @POST("dashboard/widgets/batch")
    suspend fun getDashboardWidgets(@Body body: DashboardWidgetRequest): DashboardWidgetList

    @POST("smart-scopes/{id}/books/query")
    suspend fun querySmartScopeBooks(@Path("id") id: Int, @Body query: BookQuery): BooksPage

    // --- Files / progress ---
    @GET("books/files/{fileId}/progress")
    suspend fun getFileProgress(@Path("fileId") fileId: Int): FileProgress?

    // --- Ebook bookmarks ---
    @GET("books/{bookId}/bookmarks")
    suspend fun getBookmarks(
        @Path("bookId") bookId: Int
    ): List<com.bookorbit.core.model.BookBookmark>

    @POST("books/{bookId}/bookmarks")
    suspend fun createBookmark(
        @Path("bookId") bookId: Int,
        @Body body: com.bookorbit.core.model.CreateBookBookmark,
    ): com.bookorbit.core.model.BookBookmark

    @DELETE("books/{bookId}/bookmarks/{id}")
    suspend fun deleteBookmark(@Path("bookId") bookId: Int, @Path("id") id: Int)

    // --- Audiobook bookmarks ---
    @GET("audiobooks/{bookId}/bookmarks")
    suspend fun getAudiobookBookmarks(
        @Path("bookId") bookId: Int
    ): List<com.bookorbit.core.model.AudiobookBookmark>

    @POST("audiobooks/{bookId}/bookmarks")
    suspend fun createAudiobookBookmark(
        @Path("bookId") bookId: Int,
        @Body body: com.bookorbit.core.model.CreateAudiobookBookmark,
    ): com.bookorbit.core.model.AudiobookBookmark

    @DELETE("audiobooks/{bookId}/bookmarks/{bookmarkId}")
    suspend fun deleteAudiobookBookmark(
        @Path("bookId") bookId: Int,
        @Path("bookmarkId") bookmarkId: String,
    )

    @Streaming
    @GET("cbz/files/{fileId}/pages/{page}")
    suspend fun comicPage(@Path("fileId") fileId: Int, @Path("page") page: Int): ResponseBody

    @GET("cbz/files/{fileId}/pages")
    suspend fun getComicPageCount(@Path("fileId") fileId: Int): com.bookorbit.core.model.ComicPages

    // --- Annotations (highlights + notes) ---
    @GET("annotations")
    suspend fun getAnnotationHub(
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int,
        @Query("search") search: String? = null,
        @Query("hasNote") hasNote: Boolean? = null,
        @Query("status") status: String = "active",
        @Query("sortBy") sortBy: String = "createdAt",
        @Query("sortDir") sortDir: String = "desc",
    ): com.bookorbit.core.model.HubAnnotationPage

    @GET("books/{bookId}/annotations")
    suspend fun getAnnotations(
        @Path("bookId") bookId: Int
    ): List<com.bookorbit.core.model.BookAnnotation>

    @POST("books/{bookId}/annotations")
    suspend fun createAnnotation(
        @Path("bookId") bookId: Int,
        @Body body: com.bookorbit.core.model.CreateAnnotation,
    ): com.bookorbit.core.model.BookAnnotation

    /** Patch body is a raw object so a note can be cleared with an explicit `null`. */
    @PATCH("books/{bookId}/annotations/{id}")
    suspend fun updateAnnotation(
        @Path("bookId") bookId: Int,
        @Path("id") id: Int,
        @Body body: kotlinx.serialization.json.JsonObject,
    ): com.bookorbit.core.model.BookAnnotation

    @DELETE("books/{bookId}/annotations/{id}")
    suspend fun deleteAnnotation(@Path("bookId") bookId: Int, @Path("id") id: Int)

    @GET("server-fonts") suspend fun getServerFonts(): List<com.bookorbit.feature.reader.ReaderFont>

    @GET("fonts") suspend fun getUserFonts(): List<com.bookorbit.feature.reader.ReaderFont>

    @Streaming
    @GET("{collection}/{fontId}/file")
    suspend fun serveReaderFont(
        @Path("collection") collection: String,
        @Path("fontId") fontId: Int,
    ): ResponseBody

    @GET("books/{bookId}/progress")
    suspend fun getBookFileProgress(
        @Path("bookId") bookId: Int
    ): List<com.bookorbit.core.model.BookFileProgress>

    @GET("books/{bookId}/sessions")
    suspend fun getBookReadingLog(
        @Path("bookId") bookId: Int,
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int = 20,
    ): com.bookorbit.core.model.BookReadingLog

    @POST("books/files/{fileId}/sessions")
    suspend fun saveReadingSession(
        @Path("fileId") fileId: Int,
        @Body body: com.bookorbit.core.model.SaveReadingSession,
    )

    @POST("books/files/{fileId}/progress")
    suspend fun saveFileProgress(@Path("fileId") fileId: Int, @Body body: SaveFileProgress)

    /**
     * Raw file bytes. Streamed so large files don't buffer in memory. Server 3.0+ 404s this for
     * audio formats - use [serveAudiobookAsset] there (see [AudiobookAssetResolver]).
     */
    @Streaming
    @GET("books/files/{fileId}/serve")
    suspend fun serveFile(@Path("fileId") fileId: Int): ResponseBody

    /**
     * [serveFile] with an optional `Range` (resumable downloads); the full response exposes
     * 206/Content-Range.
     */
    @Streaming
    @GET("books/files/{fileId}/serve")
    suspend fun serveFileRange(
        @Path("fileId") fileId: Int,
        @Header("Range") range: String?,
    ): Response<ResponseBody>

    // --- Audiobooks (server 3.0+) ---
    @GET("audiobooks/{bookId}/manifest")
    suspend fun getAudiobookManifest(@Path("bookId") bookId: Int): AudiobookManifest

    @Streaming
    @GET("audiobooks/{bookId}/assets/{assetId}/content")
    suspend fun serveAudiobookAsset(
        @Path("bookId") bookId: Int,
        @Path("assetId") assetId: String,
    ): ResponseBody

    /** [serveAudiobookAsset] with an optional `Range` (resumable downloads). */
    @Streaming
    @GET("audiobooks/{bookId}/assets/{assetId}/content")
    suspend fun serveAudiobookAssetRange(
        @Path("bookId") bookId: Int,
        @Path("assetId") assetId: String,
        @Header("Range") range: String?,
    ): Response<ResponseBody>

    /**
     * An [AudiobookPlaybackState], or an empty/`null` body when the user has no saved position -
     * returned raw because the JSON converter can't decode an empty 200 body.
     */
    @GET("audiobooks/{bookId}/playback-state")
    suspend fun getPlaybackState(@Path("bookId") bookId: Int): ResponseBody

    @PUT("audiobooks/{bookId}/playback-state")
    suspend fun putPlaybackState(
        @Path("bookId") bookId: Int,
        @Body body: PutAudiobookPlaybackState,
    ): AudiobookPlaybackState

    /** Cover image bytes, for caching a downloaded book's cover offline. */
    @Streaming @GET("books/{id}/cover") suspend fun serveCover(@Path("id") id: Int): ResponseBody

    @GET("books/{id}/audio-progress")
    suspend fun getAudioProgress(@Path("id") id: Int): AudioProgress?

    @PATCH("books/{id}/audio-progress")
    suspend fun saveAudioProgress(@Path("id") id: Int, @Body body: SaveAudioProgress)

    // --- Libraries ---
    @GET("libraries") suspend fun getLibraries(): List<Library>

    @POST("libraries/{id}/books")
    suspend fun getLibraryBooks(@Path("id") id: Int, @Body query: BookQuery): BooksPage

    // --- Collections ---
    @GET("collections") suspend fun getCollections(): List<Collection>

    @GET("collections")
    suspend fun getCollectionsForBook(
        @Query("bookIds") bookIds: String
    ): List<CollectionWithMembership>

    @GET("collections/{id}/books")
    suspend fun getCollectionBooks(
        @Path("id") id: Int,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
        @Query("q") q: String? = null,
    ): BooksPage

    @POST("collections/{id}/books")
    suspend fun addBooksToCollection(@Path("id") id: Int, @Body body: CollectionBookIds)

    @HTTP(method = "DELETE", path = "collections/{id}/books", hasBody = true)
    suspend fun removeBooksFromCollection(@Path("id") id: Int, @Body body: CollectionBookIds)

    // --- Smart scopes ---
    @GET("smart-scopes") suspend fun getSmartScopes(): List<SmartScope>

    @GET("smart-scopes/{id}/books")
    suspend fun getSmartScopeBooks(
        @Path("id") id: Int,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
        @Query("q") q: String? = null,
    ): BooksPage

    // --- Authors ---
    @GET("authors")
    suspend fun getAuthors(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100,
        @Query("sort") sort: String = "name",
        @Query("order") order: String = "asc",
        @Query("q") q: String? = null,
    ): AuthorsPage

    @GET("authors/{id}/books")
    suspend fun getAuthorBooks(
        @Path("id") id: Int,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100,
    ): BooksPage

    // --- Series ---
    @GET("series")
    suspend fun getSeries(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100,
        @Query("sort") sort: String = "name",
        @Query("order") order: String = "asc",
        @Query("q") q: String? = null,
    ): SeriesPage

    @GET("series/{id}/books")
    suspend fun getSeriesBooks(
        @Path("id") id: Int,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100,
    ): SeriesBooksPage

    // --- Catalog (filter typeaheads) ---
    @GET("metadata/{kind}")
    suspend fun searchCatalog(@Path("kind") kind: String, @Query("q") q: String): List<NamedResult>

    // --- Dashboard ---
    /**
     * Raw because the shape changed in 3.0 - decode with [com.bookorbit.core.model.ScrollerBooks].
     */
    @GET("dashboard/scrollers/{type}")
    suspend fun getScroller(
        @Path("type") type: String,
        @Query("limit") limit: Int = 20,
        @Query("smartScopeId") smartScopeId: Int? = null,
    ): JsonElement

    // --- Reading statistics ---
    @GET("user-statistics/summary")
    suspend fun getUserStatsSummary(): com.bookorbit.core.model.UserStatsSummary

    @GET("user-statistics/daily-reading")
    suspend fun getDailyReading(
        @Query("days") days: Int
    ): List<com.bookorbit.core.model.UserDailyReading>

    @GET("user-statistics/reading-source-distribution")
    suspend fun getReadingSources(
        @Query("days") days: Int
    ): com.bookorbit.core.model.SourceDistribution

    @GET("dashboard/widgets/reading-streak")
    suspend fun getReadingStreak(): com.bookorbit.core.model.ReadingStreakWidget

    @GET("dashboard/widgets/reading-goal")
    suspend fun getReadingGoal(): com.bookorbit.core.model.ReadingGoalWidget

    // --- Book Dock (staging / ingest review) ---
    @GET("book-dock/files")
    suspend fun getBookDockFiles(
        @Query("status") status: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
        @Query("sort") sort: String = "createdAt",
        @Query("order") order: String = "desc",
        @Query("search") search: String? = null,
    ): BookDockFilesPage

    @GET("book-dock/summary") suspend fun getBookDockSummary(): BookDockSummary

    @GET("book-dock/files/{id}") suspend fun getBookDockFile(@Path("id") id: Int): BookDockFile

    @Multipart
    @POST("book-dock/upload")
    suspend fun uploadBookDockFile(@Part file: MultipartBody.Part): BookDockFile

    @PATCH("book-dock/files/{id}")
    suspend fun updateBookDockFile(
        @Path("id") id: Int,
        @Body body: UpdateBookDockFileRequest,
    ): BookDockFile

    @DELETE("book-dock/files/{id}") suspend fun discardBookDockFile(@Path("id") id: Int)

    @POST("book-dock/files/discard") suspend fun bulkDiscardBookDock(@Body body: BookDockSelection)

    @POST("book-dock/files/apply-fetched")
    suspend fun applyFetchedBookDock(@Body body: BookDockSelection): BookDockBulkCounts

    @POST("book-dock/files/set-target")
    suspend fun setBookDockTarget(@Body body: SetTargetRequest): BookDockBulkCounts

    @POST("book-dock/finalize")
    suspend fun finalizeBookDock(@Body body: FinalizeRequest): BookDockFinalizeResult

    // --- App info ---
    @GET("app-info") suspend fun getAppInfo(): AppInfo
}
