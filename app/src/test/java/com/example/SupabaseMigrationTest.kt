package com.example

import com.example.data.model.AdMonetizationConfig
import com.example.data.model.Post
import com.example.data.model.Story
import com.example.data.model.UserProfile
import com.example.data.model.UserWallet
import com.example.data.model.ShowcaseCatalog
import com.example.data.supabase.MomiSupabaseClient
import com.example.data.supabase.MomiSupabaseSchema
import com.example.data.supabase.SupabaseRealtimeClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseMigrationTest {

    @Test
    fun normalizeSupabaseBaseUrlEnforcesHttpsAndBlocksUnsafeHosts() {
        assertEquals(
            "https://abcdefghijk.supabase.co",
            MomiSupabaseSchema.normalizeSupabaseBaseUrl("  https://ABCDEFGHIJK.supabase.co/  ")
        )
        assertEquals("", MomiSupabaseSchema.normalizeSupabaseBaseUrl("http://abcdefghijk.supabase.co"))
        assertEquals("", MomiSupabaseSchema.normalizeSupabaseBaseUrl("https://localhost:54321"))
        assertEquals("", MomiSupabaseSchema.normalizeSupabaseBaseUrl("https://127.0.0.1"))
        assertEquals("", MomiSupabaseSchema.normalizeSupabaseBaseUrl("https://192.168.1.5"))
        assertEquals("", MomiSupabaseSchema.normalizeSupabaseBaseUrl("https://user:pass@evil.supabase.co"))
        assertEquals("", MomiSupabaseSchema.normalizeSupabaseBaseUrl("https://ok.supabase.co?x=1"))
    }

    @Test
    fun safeClientAnonKeyRejectsSecretKeysAndBlanks() {
        assertFalse(MomiSupabaseSchema.isSafeClientAnonKey(""))
        assertFalse(MomiSupabaseSchema.isSafeClientAnonKey("short"))
        assertFalse(MomiSupabaseSchema.isSafeClientAnonKey("sb_secret_1234567890abcdef"))
        assertTrue(MomiSupabaseSchema.isSafeClientAnonKey("sb_publishable_1234567890abcdef"))
        assertTrue(MomiSupabaseSchema.isSafeClientAnonKey("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig"))

        val unconfigured = MomiSupabaseClient(rawBaseUrl = "", rawAnonKey = "")
        assertFalse(unconfigured.isConfigured())

        val configured = MomiSupabaseClient(
            rawBaseUrl = "https://demo-project.supabase.co",
            rawAnonKey = "sb_publishable_demo_key_123456"
        )
        assertTrue(configured.isConfigured())

        val pubHeaders = MomiSupabaseSchema.buildAuthHeaders("sb_publishable_LbrQBb1234567890")
        assertEquals("sb_publishable_LbrQBb1234567890", pubHeaders["apikey"])
        assertFalse(pubHeaders.containsKey("Authorization"))

        val pubWithSession = MomiSupabaseSchema.buildAuthHeaders(
            anonKey = "sb_publishable_LbrQBb1234567890",
            accessToken = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.user_payload.sig"
        )
        assertEquals("sb_publishable_LbrQBb1234567890", pubWithSession["apikey"])
        assertEquals(
            "Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.user_payload.sig",
            pubWithSession["Authorization"]
        )

        val legacyHeaders = MomiSupabaseSchema.buildAuthHeaders("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.anon_payload.sig")
        assertEquals(
            "Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.anon_payload.sig",
            legacyHeaders["Authorization"]
        )
    }

    @Test
    fun migrationBundleMapsFirestoreEntitiesToPostgresSchemaColumns() {
        val profile = UserProfile(
            id = "uid_1",
            userId = "uid_1",
            email = "ali@momi.app",
            username = "ali.momi",
            displayName = "Ali",
            partnerConsent = true,
            isVerified = true
        )
        val realPost = Post(
            id = "post_1",
            userId = "uid_1",
            authorUsername = "ali.momi",
            authorDisplayName = "Ali",
            caption = "Hello \"Supabase\"\n#momi",
            isBoosted = true,
            boostTier = "OWNER_RECOMMENDED",
            recommendedLabel = "Recommended by Momi"
        )
        val showcasePost = Post(
            id = "showcase_elena_1",
            userId = "uid_1",
            authorUsername = "elena.maris",
            authorDisplayName = "Elena"
        )
        val story = Story(
            id = "story_1",
            userId = "uid_1",
            username = "ali.momi",
            caption = "Story frame"
        )
        val showcaseStory = Story(
            id = "showcase_story_1",
            userId = "uid_1",
            username = "elena.maris"
        )
        val wallet = UserWallet(
            id = "uid_1",
            userId = "uid_1",
            balance = 500L,
            accountTier = "CREATOR_PRO",
            unlockedPerks = listOf("CREATOR_BOOST")
        )
        val cfg = AdMonetizationConfig(
            admobEnabled = true,
            latestVersionName = "2.3"
        )

        val bundle = MomiSupabaseSchema.buildMigrationBundleMap(
            profiles = listOf(profile),
            posts = listOf(realPost, showcasePost),
            stories = listOf(story, showcaseStory),
            wallet = wallet,
            monetizationConfig = cfg
        )

        assertEquals("momi_supabase_v1", bundle["schemaVersion"])
        @Suppress("UNCHECKED_CAST")
        val tables = bundle["tables"] as Map<String, List<Map<String, Any?>>>
        assertEquals(1, tables["profiles"]?.size)
        assertEquals(1, tables["posts"]?.size)
        assertEquals(1, tables["stories"]?.size)
        assertEquals(1, tables["wallets"]?.size)
        assertEquals(1, tables["app_config"]?.size)

        val postRow = tables["posts"]!!.first()
        assertEquals("post_1", postRow["id"])
        assertEquals("OWNER_RECOMMENDED", postRow["boost_tier"])

        val appCfgRow = tables["app_config"]!!.first()
        assertEquals("monetization", appCfgRow["id"])
        assertEquals("2.3", appCfgRow["latest_version_name"])

        val jsonText = MomiSupabaseSchema.buildMigrationBundleJson(
            profiles = listOf(profile),
            posts = listOf(realPost, showcasePost),
            stories = listOf(story, showcaseStory),
            wallet = wallet,
            monetizationConfig = cfg
        )
        assertTrue(jsonText.contains("\"schemaVersion\": \"momi_supabase_v1\""))
        assertTrue(jsonText.contains("Hello \\\"Supabase\\\"\\n#momi"))
        assertFalse(jsonText.contains("showcase_elena_1"))
        assertFalse(jsonText.contains("showcase_story_1"))
        assertTrue(MomiSupabaseSchema.TABLES.containsAll(listOf("profiles", "posts", "wallets", "app_config")))
    }

    @Test
    fun communityPagesGroupsShowcaseAndAnnouncementFieldsAreSupported() {
        val page = com.example.data.model.MomiPage(
            id = "pg_1",
            ownerUid = "u1",
            ownerUsername = "ali",
            name = "Momi Lens",
            category = "Photography",
            followersCount = 15
        )
        val group = com.example.data.model.MomiGroup(
            id = "gr_1",
            ownerUid = "u1",
            ownerUsername = "ali",
            name = "Film Club",
            privacy = "PUBLIC",
            membersCount = 8
        )
        val starter = com.example.data.model.ShowcaseAccount(
            username = "elena.maris",
            displayName = "Elena Maris",
            isAuthorized = true
        )
        val cfg = AdMonetizationConfig(
            announcementId = "ann_42",
            announcementTitle = "Momi v2.3 In-App Notes",
            announcementBody = "Pages & Groups are live!",
            latestVersionName = "2.3",
            releaseNotes = "Smooth live rooms and starter console"
        )
        val post = Post(
            id = "p_comm",
            userId = "u1",
            authorUsername = "ali",
            authorDisplayName = "Ali",
            pageId = page.id,
            communityName = page.name
        )

        assertEquals("Momi Lens", page.name)
        assertEquals("Film Club", group.name)
        assertTrue(starter.isAuthorized)
        assertEquals("ann_42", cfg.announcementId)
        assertEquals("2.3", cfg.latestVersionName)
        assertEquals("pg_1", post.pageId)
        assertTrue(
            MomiSupabaseSchema.TABLES.containsAll(
                listOf("pages", "page_follows", "groups", "group_members", "showcase_accounts", "user_interactions")
            )
        )
    }

    @Test
    fun realtimeWebSocketHelpersAndShowcaseCatalogWork() {
        val wsUrl = SupabaseRealtimeClient.buildRealtimeWebSocketUrl(
            rawBaseUrl = "https://qotuvugkapaspowhbsbf.supabase.co/",
            rawAnonKey = "sb_publishable_LbrQBbU_4qH18qjopmNwIg_ALsMhlln"
        )
        assertEquals(
            "wss://qotuvugkapaspowhbsbf.supabase.co/realtime/v1/websocket?apikey=sb_publishable_LbrQBbU_4qH18qjopmNwIg_ALsMhlln&vsn=1.0.0",
            wsUrl
        )
        assertEquals(
            "",
            SupabaseRealtimeClient.buildRealtimeWebSocketUrl(
                rawBaseUrl = "https://qotuvugkapaspowhbsbf.supabase.co",
                rawAnonKey = "sb_secret_forbidden"
            )
        )

        val joinPayload = SupabaseRealtimeClient.buildJoinPayload(ref = "3", accessToken = "jwt_abc")
        assertTrue(joinPayload.contains("\"event\":\"phx_join\""))
        assertTrue(joinPayload.contains("\"topic\":\"realtime:public\""))
        assertTrue(joinPayload.contains("\"access_token\":\"jwt_abc\""))
        assertTrue(joinPayload.contains("\"postgres_changes\""))
        assertTrue(joinPayload.contains("\"table\":\"posts\""))
        assertTrue(joinPayload.contains("\"table\":\"comments\""))
        assertTrue(joinPayload.contains("\"table\":\"user_interactions\""))

        val wildcardPayload = SupabaseRealtimeClient.buildJoinPayload(ref = "4", tables = emptyList())
        assertTrue(wildcardPayload.contains("""[{"event":"*","schema":"public"}]"""))

        val parsed = SupabaseRealtimeClient.parseRealtimeChangeMessage(
            """
            {
              "topic": "realtime:public",
              "event": "postgres_changes",
              "payload": {
                "data": {
                  "schema": "public",
                  "table": "chat_messages",
                  "type": "INSERT",
                  "record": { "id": "msg_1", "thread_id": "u1__u2" }
                }
              }
            }
            """.trimIndent()
        )
        assertNotNull(parsed)
        assertEquals("chat_messages", parsed?.table)
        assertEquals("INSERT", parsed?.eventType)
        assertEquals("u1__u2", parsed?.recordFields?.get("thread_id"))

        val parsedUnlike = SupabaseRealtimeClient.parseRealtimeChangeMessage(
            """
            {
              "topic": "realtime:public",
              "event": "postgres_changes",
              "payload": {
                "data": {
                  "schema": "public",
                  "table": "user_interactions",
                  "type": "DELETE",
                  "old_record": { "user_id": "u2", "target_type": "LIKED_POST", "target_id": "post_99" }
                }
              }
            }
            """.trimIndent()
        )
        assertNotNull(parsedUnlike)
        assertEquals("user_interactions", parsedUnlike?.table)
        assertEquals("DELETE", parsedUnlike?.eventType)
        assertEquals("LIKED_POST", parsedUnlike?.oldRecordFields?.get("target_type"))
        assertEquals("post_99", parsedUnlike?.oldRecordFields?.get("target_id"))

        assertEquals(6, ShowcaseCatalog.PERSONAS.size)
        assertTrue(ShowcaseCatalog.COMMENTS.size >= 4)
    }

    @Test
    fun jwtExpiryDetectionIdentifiesExpiredAndFreshTokens() {
        fun encodeB64Url(text: String): String {
            val encoded = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(text.toByteArray(Charsets.UTF_8))
            return encoded
        }
        val header = encodeB64Url("""{"alg":"HS256","typ":"JWT"}""")
        val pastExpSec = 1_700_000_000L
        val futureExpSec = (System.currentTimeMillis() / 1000L) + 3_600L
        val expiredJwt = "$header.${encodeB64Url("""{"sub":"u1","exp":$pastExpSec}""")}.sig"
        val freshJwt = "$header.${encodeB64Url("""{"sub":"u1","exp":$futureExpSec}""")}.sig"

        assertEquals(pastExpSec * 1000L, MomiSupabaseSchema.extractJwtExpiryEpochMs(expiredJwt))
        assertTrue(MomiSupabaseSchema.isJwtExpiredOrExpiringSoon(expiredJwt))
        assertFalse(MomiSupabaseSchema.isJwtExpiredOrExpiringSoon(freshJwt))
        assertFalse(MomiSupabaseSchema.isJwtExpiredOrExpiringSoon(""))
    }

    @Test
    fun profileUpsertIncludesEmailAndPhoneAndLocalCachePreservesFullPhotoAndBio() {
        val longAvatarBase64 = "A".repeat(95_000)
        val profile = UserProfile(
            id = "uid_42",
            userId = "uid_42",
            username = "momi.test",
            email = "  Test@Momi.App ",
            phone = "+92 300-1234567",
            displayName = "Ali Updated",
            category = "Photographer",
            bio = "Capturing streets and golden hour.",
            website = "https://momi.app/@ali",
            avatarKey = "avatar_aria",
            avatarUrl = "https://example.supabase.co/storage/v1/object/public/momi-avatars/avatars/uid_42.jpg",
            avatarData = longAvatarBase64,
            followersCount = 12L,
            followingCount = 7L,
            isVerified = true,
            partnerConsent = true
        )

        val row = MomiSupabaseSchema.toProfileRow(profile)
        assertEquals("test@momi.app", row["email"])
        assertEquals("+923001234567", row["phone"])
        assertEquals("Ali Updated", row["display_name"])
        assertEquals("Capturing streets and golden hour.", row["bio"])
        assertEquals(longAvatarBase64, row["avatar_data"])

        val encodedJson = com.example.ui.viewmodel.ProfileLocalCacheCodec.serializeProfileToJson(profile)
        assertTrue(encodedJson.contains("\"displayName\": \"Ali Updated\""))
        assertTrue(encodedJson.contains("\"phone\": \"+92 300-1234567\"") || encodedJson.contains("\"+92 300-1234567\""))
        assertTrue(encodedJson.contains("\"bio\": \"Capturing streets and golden hour.\""))
        assertTrue(encodedJson.contains(longAvatarBase64))
        assertTrue(encodedJson.contains("\"avatarUrl\": \"https://example.supabase.co/storage/v1/object/public/momi-avatars/avatars/uid_42.jpg\""))
        assertTrue(encodedJson.contains("\"followersCount\": 12"))
        assertTrue(encodedJson.contains("\"followingCount\": 7"))
        assertTrue(encodedJson.contains("\"partnerConsent\": true"))
    }

    @Test
    fun nextPrebufferPlayablePostSelectsUpcomingVideo() {
        val posts = listOf(
            Post(id = "photo_1", mediaType = "IMAGE"),
            Post(id = "video_1", mediaType = "VIDEO", videoUrl = "https://example.com/1.mp4"),
            Post(id = "photo_2", mediaType = "IMAGE"),
            Post(id = "video_2", mediaType = "VIDEO", videoUrl = "https://example.com/2.mp4")
        )
        val playableIds = setOf("video_1", "video_2")

        assertEquals(
            "video_2",
            com.example.ui.screens.findNextPrebufferPlayablePostId(
                posts = posts,
                playablePostIds = playableIds,
                activePlayablePostId = "video_1",
                firstVisiblePostIndex = 0
            )
        )
        assertEquals(
            "video_1",
            com.example.ui.screens.findNextPrebufferPlayablePostId(
                posts = posts,
                playablePostIds = playableIds,
                activePlayablePostId = null,
                firstVisiblePostIndex = 0
            )
        )
        assertEquals(
            null,
            com.example.ui.screens.findNextPrebufferPlayablePostId(
                posts = posts,
                playablePostIds = playableIds,
                activePlayablePostId = "video_2",
                firstVisiblePostIndex = 2
            )
        )
    }

    @Test
    fun storyBackgroundColorAndTextOverlayEncodeDecodeSafely() {
        val bgKey = com.example.util.StoryOverlayCodec.encodeImageKey(
            imageKey = "img_post_coastal",
            backgroundColorKey = "maroon"
        )
        assertEquals("bg:maroon", bgKey)
        assertTrue(bgKey.length <= 64)
        assertEquals("maroon", com.example.util.StoryOverlayCodec.decodeBackgroundColorKey(bgKey))
        assertEquals("", com.example.util.StoryOverlayCodec.decodeBackgroundColorKey("img_post_coastal"))
        assertTrue(com.example.util.StoryBackgroundCatalog.isColorKey("sunset"))
        assertFalse(com.example.util.StoryBackgroundCatalog.isColorKey("unknown"))

        val encodedCaption = com.example.util.StoryOverlayCodec.encodeCaptionWithOverlay(
            caption = "Evening vibe",
            textOverlay = "100% Golden Hour [Live]\nTap to listen",
            styleCode = "N",
            positionY = 0.24f
        )
        assertTrue(encodedCaption.length <= 300)
        val decoded = com.example.util.StoryOverlayCodec.decodeCaptionWithOverlay(encodedCaption)
        assertEquals("100% Golden Hour [Live]\nTap to listen", decoded.textOverlay)
        assertEquals("N", decoded.styleCode)
        assertEquals(0.24f, decoded.positionY, 0.01f)
        assertEquals("Evening vibe", decoded.caption)

        val legacyDecoded = com.example.util.StoryOverlayCodec.decodeCaptionWithOverlay("Plain legacy caption")
        assertEquals("", legacyDecoded.textOverlay)
        assertEquals("Plain legacy caption", legacyDecoded.caption)

        val bgFilteredKey = com.example.util.StoryOverlayCodec.encodeImageKey(
            imageKey = "img_post_coastal",
            backgroundColorKey = "maroon",
            filterTag = "TEAL_ORANGE"
        )
        assertEquals("bg:maroon|flt:TEAL_ORANGE", bgFilteredKey)
        assertTrue(bgFilteredKey.length <= 64)
        assertEquals("maroon", com.example.util.StoryOverlayCodec.decodeBackgroundColorKey(bgFilteredKey))
        assertEquals("TEAL_ORANGE", com.example.util.StoryOverlayCodec.decodeFilterTag(bgFilteredKey))
        assertEquals("img_post_coastal", com.example.util.StoryOverlayCodec.decodeBaseImageKey(bgFilteredKey))

        val photoFilteredKey = com.example.util.StoryOverlayCodec.encodeImageKey(
            imageKey = "img_post_neon_street",
            backgroundColorKey = "",
            filterTag = "VHS"
        )
        assertEquals("img_post_neon_street|flt:VHS", photoFilteredKey)
        assertEquals("img_post_neon_street", com.example.util.StoryOverlayCodec.decodeBaseImageKey(photoFilteredKey))
        assertEquals("VHS", com.example.util.StoryOverlayCodec.decodeFilterTag(photoFilteredKey))

        val story = Story(
            id = "story_bg_1",
            userId = "uid_1",
            username = "ali.momi",
            imageKey = "img_post_coastal",
            mediaType = "IMAGE",
            caption = "Golden mood",
            filterTag = "CYBER",
            backgroundColorKey = "violet",
            textOverlay = "Hello 24h story!",
            textOverlayStyle = "L",
            textOverlayPositionY = 0.76f
        )
        val row = MomiSupabaseSchema.toStoryRow(story)
        assertEquals("bg:violet|flt:CYBER", row["image_key"])
        assertEquals("CYBER", com.example.util.StoryOverlayCodec.decodeFilterTag(row["image_key"] as String))
        assertEquals("IMAGE", row["media_type"])
        val rowCaption = row["caption"] as String
        assertTrue(rowCaption.length <= 300)
        val decodedFromRow = com.example.util.StoryOverlayCodec.decodeCaptionWithOverlay(rowCaption)
        assertEquals("Hello 24h story!", decodedFromRow.textOverlay)
        assertEquals("L", decodedFromRow.styleCode)
        assertEquals(0.76f, decodedFromRow.positionY, 0.01f)
        assertEquals("Golden mood", decodedFromRow.caption)

        val now = 1_700_000_000_000L
        assertEquals(
            "23h left",
            com.example.util.StoryOverlayCodec.formatRemainingTtl(createdAtMs = now - 3_600_000L, nowMs = now)
        )
        assertEquals(
            "45m left",
            com.example.util.StoryOverlayCodec.formatRemainingTtl(
                createdAtMs = now - (23 * 3_600_000L + 15 * 60_000L),
                nowMs = now
            )
        )
    }

    @Test
    fun whatsAppPhoneEmailNormalizationAndEightyMinuteVideoClampWork() {
        assertEquals(4_800_000L, MomiSupabaseSchema.MAX_VIDEO_DURATION_MS)
        assertEquals("+923001234567", MomiSupabaseSchema.normalizePhoneE164("+92 300-1234567"))
        assertEquals("+923001234567", MomiSupabaseSchema.normalizePhoneE164("0092 (300) 1234567"))
        assertEquals("+14155550123", MomiSupabaseSchema.normalizePhoneE164("14155550123"))
        assertEquals("", MomiSupabaseSchema.normalizePhoneE164("123"))
        assertTrue(MomiSupabaseSchema.isValidPhoneE164("+923001234567"))
        assertFalse(MomiSupabaseSchema.isValidPhoneE164("+01234567"))

        assertEquals("syali6511@gmail.com", MomiSupabaseSchema.normalizeEmail("  SyAli6511@Gmail.COM  "))
        assertTrue(MomiSupabaseSchema.isValidEmailAddress("creator@momi.app"))
        assertFalse(MomiSupabaseSchema.isValidEmailAddress("bad-email"))

        val eightyMinPost = Post(
            id = "post_80m",
            userId = "uid_1",
            authorUsername = "ali.momi",
            authorDisplayName = "Ali",
            mediaType = "VIDEO",
            imageUrl = "https://example.supabase.co/storage/v1/object/public/momi-media/posts/uid_1/post_80m_cover.jpg",
            videoUrl = "https://example.supabase.co/storage/v1/object/public/momi-videos/videos/uid_1/post_80m.mp4",
            videoDurationMs = 4_800_000L
        )
        val row80m = MomiSupabaseSchema.toPostRow(eightyMinPost)
        assertEquals(4_800_000L, row80m["video_duration_ms"])
        assertEquals(
            "https://example.supabase.co/storage/v1/object/public/momi-media/posts/uid_1/post_80m_cover.jpg",
            row80m["image_url"]
        )
        assertEquals(
            "https://example.supabase.co/storage/v1/object/public/momi-videos/videos/uid_1/post_80m.mp4",
            row80m["video_url"]
        )

        val overLimitRow = MomiSupabaseSchema.toPostRow(eightyMinPost.copy(videoDurationMs = 9_999_999L))
        assertEquals(4_800_000L, overLimitRow["video_duration_ms"])
    }

    @Test
    fun whitelistEmailGuardShowcaseSchemaAndCleanupSqlAreConfigured() {
        assertTrue(MomiSupabaseClient.isWhitelistedAccountEmail("syali6511@gmail.com"))
        assertTrue(MomiSupabaseClient.isWhitelistedAccountEmail("  SYALI6511@GMAIL.COM  "))
        assertTrue(MomiSupabaseClient.isWhitelistedAccountEmail("hassan.ali62313@gmail.com"))
        assertTrue(MomiSupabaseClient.isWhitelistedAccountEmail("Hassan.Ali62313@Gmail.com"))
        assertFalse(MomiSupabaseClient.isWhitelistedAccountEmail("creator_other@gmail.com"))
        assertFalse(MomiSupabaseClient.isWhitelistedAccountEmail(""))

        val starter = com.example.data.model.ShowcaseAccount(
            username = "zara.studio",
            displayName = "Zara Noor",
            avatarKey = "avatar_elena",
            avatarUrl = "https://example.supabase.co/storage/v1/object/public/momi-avatars/starters/zara.jpg",
            bio = "Editorial showcase",
            category = "Style",
            location = "Lahore",
            isAuthorized = true,
            isVerified = true
        )
        val starterRow = MomiSupabaseSchema.toShowcaseAccountRow(starter)
        assertEquals("zara.studio", starterRow["username"])
        assertEquals(
            "https://example.supabase.co/storage/v1/object/public/momi-avatars/starters/zara.jpg",
            starterRow["avatar_url"]
        )
        assertEquals(true, starterRow["is_verified"])
        assertEquals(true, starterRow["is_authorized"])

        val cleanupFile = listOf(
            java.io.File("supabase/cleanup_non_whitelist.sql"),
            java.io.File("../supabase/cleanup_non_whitelist.sql")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected supabase/cleanup_non_whitelist.sql to exist", cleanupFile)
        val cleanupSql = cleanupFile!!.readText()
        assertTrue(cleanupSql.contains("syali6511@gmail.com"))
        assertTrue(cleanupSql.contains("hassan.ali62313@gmail.com"))
        assertTrue(cleanupSql.contains("showcase_"))

        val schemaFile = listOf(
            java.io.File("supabase/schema.sql"),
            java.io.File("../supabase/schema.sql")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected supabase/schema.sql to exist", schemaFile)
        val schemaSql = schemaFile!!.readText()
        assertTrue(schemaSql.contains("avatar_url"))
        assertTrue(schemaSql.contains("is_verified"))

        val seedFile = listOf(
            java.io.File("supabase/seed.sql"),
            java.io.File("../supabase/seed.sql")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected supabase/seed.sql to exist", seedFile)
        val seedSql = seedFile!!.readText()
        assertFalse(seedSql.contains("creator_aria"))
        assertFalse(seedSql.contains("seed_post_"))
    }

    @Test
    fun twoGbVideoBucketStorageUpdatePolicyAndSyncSafetyParsersWork() {
        val schemaFile = listOf(
            java.io.File("supabase/schema.sql"),
            java.io.File("../supabase/schema.sql")
        ).firstOrNull { it.exists() }
        val enableSyncFile = listOf(
            java.io.File("supabase/enable_sync.sql"),
            java.io.File("../supabase/enable_sync.sql")
        ).firstOrNull { it.exists() }
        assertNotNull(schemaFile)
        assertNotNull(enableSyncFile)

        val schemaSql = schemaFile!!.readText()
        val enableSyncSql = enableSyncFile!!.readText()
        assertTrue(schemaSql.contains("2147483648"))
        assertTrue(enableSyncSql.contains("2147483648"))
        assertTrue(schemaSql.contains("momi_storage_auth_update"))
        assertTrue(schemaSql.contains("momi_storage_auth_upload"))

        val emptyBundle = com.example.data.supabase.SupabaseFeedBundle()
        assertTrue(emptyBundle.failedTables.isEmpty())

        val bundle = com.example.data.supabase.SupabaseFeedBundle(
            failedTables = setOf("posts", "notifications")
        )
        assertTrue("posts" in bundle.failedTables)
        assertTrue("notifications" in bundle.failedTables)
        assertFalse("stories" in bundle.failedTables)

        val clientSource = listOf(
            java.io.File("app/src/main/java/com/example/data/supabase/MomiSupabaseClient.kt"),
            java.io.File("src/main/java/com/example/data/supabase/MomiSupabaseClient.kt")
        ).firstOrNull { it.exists() }?.readText().orEmpty()
        assertTrue(clientSource.contains("file.length() > 6_000_000L"))
        assertTrue(clientSource.contains("internal fun parseProfileRecord("))
        assertTrue(clientSource.contains("internal fun parseStoryRecord("))

        val vmSource = listOf(
            java.io.File("app/src/main/java/com/example/ui/viewmodel/MomiViewModel.kt"),
            java.io.File("src/main/java/com/example/ui/viewmodel/MomiViewModel.kt")
        ).firstOrNull { it.exists() }?.readText().orEmpty()
        assertTrue(vmSource.contains("pendingResyncRequested"))
        assertTrue(vmSource.contains("ensureFreshAccessToken()"))
        assertTrue(vmSource.contains("applyRealtimeStoryEvent"))
        assertTrue(vmSource.contains("applyRealtimeProfileEvent"))
    }

    @Test
    fun videoNormalizationPlanNormalizesResolutionFpsCodecAndLongDuration() {
        val landscape4k60 = com.example.util.VideoSourceMetadata(
            widthPx = 3840,
            heightPx = 2160,
            rotationDegrees = 0,
            frameRateFps = 60f,
            bitrateBps = 18_000_000L,
            durationMs = 45_000L,
            mimeType = "video/avc",
            fileSizeBytes = 100_000_000L,
            fileExtension = "mp4"
        )
        val plan4k = com.example.util.MediaAssets.computeVideoNormalizationPlan(landscape4k60)
        assertTrue(plan4k.shouldTranscode)
        assertTrue(plan4k.needsResolutionScale)
        assertTrue(plan4k.needsFrameRateCap)
        assertEquals(1080, plan4k.targetShortEdgePx)
        assertEquals(1080, plan4k.targetOutputHeightPx)
        assertEquals(30f, plan4k.targetFps)
        assertEquals(com.example.util.MediaAssets.NORMALIZED_DEFAULT_VIDEO_BITRATE, plan4k.targetBitrateBps)

        val portraitHevc60 = com.example.util.VideoSourceMetadata(
            widthPx = 1920,
            heightPx = 1080,
            rotationDegrees = 90,
            frameRateFps = 60f,
            bitrateBps = 10_000_000L,
            durationMs = 20_000L,
            mimeType = "video/hevc",
            fileSizeBytes = 25_000_000L,
            fileExtension = "mov"
        )
        val planPortrait = com.example.util.MediaAssets.computeVideoNormalizationPlan(portraitHevc60)
        assertTrue(planPortrait.shouldTranscode)
        assertFalse(planPortrait.needsResolutionScale)
        assertTrue(planPortrait.needsFrameRateCap)
        assertTrue(planPortrait.needsCodecOrBitrateNormalization)
        assertEquals(1080, planPortrait.targetShortEdgePx)
        assertEquals(1920, planPortrait.targetOutputHeightPx)

        val alreadyCompliant = com.example.util.VideoSourceMetadata(
            widthPx = 720,
            heightPx = 1280,
            rotationDegrees = 0,
            frameRateFps = 30f,
            bitrateBps = 2_000_000L,
            durationMs = 30_000L,
            mimeType = "video/avc",
            fileSizeBytes = 7_500_000L,
            fileExtension = "mp4"
        )
        val planCompliant = com.example.util.MediaAssets.computeVideoNormalizationPlan(alreadyCompliant)
        assertFalse(planCompliant.shouldTranscode)
        assertFalse(planCompliant.needsResolutionScale)
        assertFalse(planCompliant.needsFrameRateCap)
        assertFalse(planCompliant.needsCodecOrBitrateNormalization)

        val missingFpsTagCompliant = alreadyCompliant.copy(frameRateFps = 0f, widthPx = 1080, heightPx = 1920, bitrateBps = 5_000_000L)
        val planMissingFps = com.example.util.MediaAssets.computeVideoNormalizationPlan(missingFpsTagCompliant)
        assertFalse(planMissingFps.shouldTranscode)
        assertFalse(planMissingFps.needsFrameRateCap)

        val eightyMinuteVideo = com.example.util.VideoSourceMetadata(
            widthPx = 1920,
            heightPx = 1080,
            rotationDegrees = 0,
            frameRateFps = 30f,
            bitrateBps = 10_000_000L,
            durationMs = 4_800_000L,
            mimeType = "video/avc",
            fileSizeBytes = 1_500_000_000L,
            fileExtension = "mp4"
        )
        val planLong = com.example.util.MediaAssets.computeVideoNormalizationPlan(eightyMinuteVideo)
        assertTrue(planLong.shouldTranscode)
        assertEquals(com.example.util.MediaAssets.NORMALIZED_LONG_VIDEO_BITRATE, planLong.targetBitrateBps)
    }

    @Test
    fun videoOptimizationEstimateAndFileSizeFormattingWork() {
        val portrait1080p60 = com.example.util.VideoSourceMetadata(
            widthPx = 1920,
            heightPx = 1080,
            rotationDegrees = 90,
            frameRateFps = 60f,
            bitrateBps = 12_000_000L,
            durationMs = 60_000L,
            mimeType = "video/hevc",
            fileSizeBytes = 90_000_000L,
            fileExtension = "mov"
        )
        val estPortrait = com.example.util.MediaAssets.estimateVideoOptimization(portrait1080p60)
        assertTrue(estPortrait.willTranscode)
        assertEquals(1080, estPortrait.sourceWidthPx)
        assertEquals(1920, estPortrait.sourceHeightPx)
        assertEquals(1080, estPortrait.targetWidthPx)
        assertEquals(1920, estPortrait.targetHeightPx)
        assertEquals(30f, estPortrait.targetFps)
        assertTrue(estPortrait.estimatedOutputBytes in 28_000_000L..34_000_000L)

        // Story 30s trim halves duration and reduces estimated size proportionally
        val estTrimmed = com.example.util.MediaAssets.estimateVideoOptimization(portrait1080p60, effectiveDurationMs = 30_000L)
        assertTrue(estTrimmed.estimatedOutputBytes in 14_000_000L..17_000_000L)
        assertTrue(estTrimmed.estimatedOutputBytes < estPortrait.estimatedOutputBytes)

        val compliantClip = com.example.util.VideoSourceMetadata(
            widthPx = 1280,
            heightPx = 720,
            rotationDegrees = 0,
            frameRateFps = 30f,
            bitrateBps = 2_000_000L,
            durationMs = 20_000L,
            mimeType = "video/avc",
            fileSizeBytes = 5_242_880L,
            fileExtension = "mp4"
        )
        val estCompliant = com.example.util.MediaAssets.estimateVideoOptimization(compliantClip)
        assertFalse(estCompliant.willTranscode)
        assertEquals(1280, estCompliant.targetWidthPx)
        assertEquals(720, estCompliant.targetHeightPx)
        assertEquals(5_242_880L, estCompliant.estimatedOutputBytes)

        assertEquals("--", com.example.util.MediaAssets.formatFileSize(0L))
        assertEquals("512 B", com.example.util.MediaAssets.formatFileSize(512L))
        assertEquals("500 KB", com.example.util.MediaAssets.formatFileSize(500L * 1024L))
        assertEquals("5.0 MB", com.example.util.MediaAssets.formatFileSize(5_242_880L))
        assertEquals("1.50 GB", com.example.util.MediaAssets.formatFileSize(1_610_612_736L))
        assertEquals("30 fps", com.example.util.MediaAssets.formatFrameRate(30f))
        assertEquals("29.9 fps", com.example.util.MediaAssets.formatFrameRate(29.94f))
    }

    @Test
    fun videoChaptersParsingWorks() {
        val chapters = com.example.util.VideoChapterCodec.parseChapters(
            caption = "Full match highlights!\n00:00 Intro\n1:15 Break & Run\n01:02:30 Final 8-Ball\n99:99 Bad",
            maxDurationMs = 4_000_000L
        )
        assertEquals(3, chapters.size)
        assertEquals(0L, chapters[0].startMs)
        assertEquals("Intro", chapters[0].title)
        assertEquals(75_000L, chapters[1].startMs)
        assertEquals("Break & Run", chapters[1].title)
        assertEquals(3_750_000L, chapters[2].startMs)
        assertEquals("Final 8-Ball", chapters[2].title)
    }

    @Test
    fun dpPreservationAndFeedSyncEmptyResponseGuardWork() {
        val prevWithDp = com.example.data.model.UserProfile(
            id = "u1",
            userId = "u1",
            username = "syali",
            email = "syali6511@gmail.com",
            displayName = "Syed Ali",
            avatarUrl = "https://example.supabase.co/storage/v1/object/public/momi-avatars/u1.jpg",
            avatarData = "base64_avatar_blob"
        )
        // Partial remote profile update (e.g., Realtime omitting avatar_data or transient null avatar_url)
        val partialRemote = com.example.data.model.UserProfile(
            id = "u1",
            userId = "u1",
            username = "syali",
            email = "",
            displayName = "Syed Ali Updated",
            avatarUrl = null,
            avatarData = null
        )

        val preserved = com.example.ui.viewmodel.ProfileLocalCacheCodec.mergeRemoteProfilePreservingDp(
            remote = partialRemote,
            previousLocal = prevWithDp,
            fallbackAvatarUrl = "https://oauth-fallback.example.com/photo.jpg",
            cleanEmail = "syali6511@gmail.com",
            cleanPhone = null,
            avatarExplicitlyRemoved = false
        )
        assertEquals(prevWithDp.avatarUrl, preserved.avatarUrl)
        assertEquals(prevWithDp.avatarData, preserved.avatarData)
        assertEquals("syali6511@gmail.com", preserved.email)

        // When both remote & local lack DP, OAuth/session fallback avatarUrl is applied
        val withFallback = com.example.ui.viewmodel.ProfileLocalCacheCodec.mergeRemoteProfilePreservingDp(
            remote = partialRemote,
            previousLocal = null,
            fallbackAvatarUrl = "https://oauth-fallback.example.com/photo.jpg",
            cleanEmail = "syali6511@gmail.com",
            cleanPhone = null,
            avatarExplicitlyRemoved = false
        )
        assertEquals("https://oauth-fallback.example.com/photo.jpg", withFallback.avatarUrl)

        // Explicit removal clears avatar everywhere
        val explicitlyCleared = com.example.ui.viewmodel.ProfileLocalCacheCodec.mergeRemoteProfilePreservingDp(
            remote = partialRemote,
            previousLocal = prevWithDp,
            fallbackAvatarUrl = "https://oauth-fallback.example.com/photo.jpg",
            cleanEmail = "syali6511@gmail.com",
            cleanPhone = null,
            avatarExplicitlyRemoved = true
        )
        assertNull(explicitlyCleared.avatarUrl)
        assertNull(explicitlyCleared.avatarData)

        // Feed sync guard: preserve existing posts if posts failed OR if both posts & profiles returned 200 []
        val samplePost = com.example.data.model.Post(id = "p1", userId = "u1", caption = "Hello")
        assertTrue(
            com.example.ui.viewmodel.ProfileLocalCacheCodec.shouldPreserveCachedPostsOnSync(
                incomingPosts = emptyList(),
                incomingProfiles = listOf(prevWithDp),
                failedTables = setOf("posts"),
                existingPosts = listOf(samplePost)
            )
        )
        assertTrue(
            com.example.ui.viewmodel.ProfileLocalCacheCodec.shouldPreserveCachedPostsOnSync(
                incomingPosts = emptyList(),
                incomingProfiles = emptyList(),
                failedTables = emptySet(),
                existingPosts = listOf(samplePost)
            )
        )
        // Legitimate empty feed when profiles loaded cleanly
        assertFalse(
            com.example.ui.viewmodel.ProfileLocalCacheCodec.shouldPreserveCachedPostsOnSync(
                incomingPosts = emptyList(),
                incomingProfiles = listOf(prevWithDp),
                failedTables = emptySet(),
                existingPosts = listOf(samplePost)
            )
        )
    }

    @Test
    fun pkrPricingAndAdminControlCodecsWork() {
        // Default PKR catalog pricing & formatting
        val defaultPkr = com.example.data.model.PkrPaymentConfig()
        val firstPack = com.example.data.model.MomiCreditCatalog.packages.first()
        assertEquals(280L, defaultPkr.pricePkrForPackage(firstPack))
        assertEquals("PKR 1,950", com.example.data.model.MomiCreditCatalog.formatPkr(1950L))
        assertEquals(400L, defaultPkr.pricePkrForCustomCredits(100L))

        // Custom PKR-per-credit override applies to both packs and custom credits
        val customRatePkr = com.example.data.model.PkrPaymentConfig(pkrPerCredit = 5L)
        assertEquals(250L, customRatePkr.pricePkrForPackage(firstPack))
        assertEquals(1250L, customRatePkr.pricePkrForCustomCredits(250L))

        // PKR payment reference encoding/decoding (pending & rejected)
        val encodedPending = com.example.data.model.CreditTransaction.encodePkrPaymentRef(
            amountPkr = 1950L,
            channel = "JazzCash",
            tid = "TID-998877",
            senderAccount = "0300-1122334",
            rejected = false
        )
        val pendingTx = com.example.data.model.CreditTransaction(
            txId = "pkr_1",
            type = com.example.data.model.CreditTransaction.TYPE_TOP_UP,
            creditsAmount = 500L,
            pricePkr = 1950L,
            paymentMethod = com.example.data.model.CreditTransaction.METHOD_PKR_TRANSFER,
            paymentRef = encodedPending,
            status = com.example.data.model.CreditTransaction.STATUS_PENDING
        )
        assertTrue(pendingTx.isPkrPendingRequest)
        assertFalse(pendingTx.isPkrRejected)
        assertEquals(1950L, pendingTx.effectivePricePkr)
        assertEquals("JazzCash", pendingTx.parsedPkrMeta?.channel)
        assertEquals("TID-998877", pendingTx.parsedPkrMeta?.transactionId)

        val encodedRejected = com.example.data.model.CreditTransaction.encodePkrPaymentRef(
            amountPkr = 1950L,
            channel = "JazzCash",
            tid = "TID-998877",
            senderAccount = "0300-1122334",
            rejected = true
        )
        val rejectedTx = pendingTx.copy(
            paymentRef = encodedRejected,
            status = com.example.data.model.CreditTransaction.STATUS_REJECTED
        )
        assertTrue(rejectedTx.isPkrRejected)
        assertFalse(rejectedTx.isPkrPendingRequest)

        // Admin adjustment ref round-trip
        val adminRef = com.example.data.model.CreditTransaction.encodeAdminAdjustmentRef(
            action = com.example.data.model.AdminCreditActionMode.SET,
            amount = 50_000L,
            newBalance = 50_000L,
            note = "Owner Reserve Set"
        )
        val parsedAdmin = com.example.data.model.CreditTransaction.parseAdminAdjustmentRef(adminRef)
        assertNotNull(parsedAdmin)
        assertEquals(com.example.data.model.AdminCreditActionMode.SET, parsedAdmin!!.action)
        assertEquals(50_000L, parsedAdmin.resultingBalance)
        assertEquals("Owner Reserve Set", parsedAdmin.note)
    }

    @Test
    fun feedInlineCommentsModelSchemaAndSupabaseWiringAreConsistent() {
        val comment = com.example.data.model.Comment(
            id = "cmt_101",
            userId = "u_1",
            authorUsername = "ali.momi",
            authorAvatarKey = "avatar_aria",
            text = "Great shot!",
            likesCount = 3L,
            postId = "post_abc"
        )
        assertEquals("post_abc", comment.postId)

        val row = MomiSupabaseSchema.toCommentRow(
            postId = comment.postId,
            comment = comment
        )
        assertEquals("cmt_101", row["id"])
        assertEquals("post_abc", row["post_id"])
        assertEquals("u_1", row["user_id"])
        assertEquals("ali.momi", row["author_username"])
        assertEquals("Great shot!", row["text"])
        assertEquals(3L, row["likes_count"])

        val bundle = com.example.data.supabase.SupabaseFeedBundle(
            commentsByPost = mapOf("post_abc" to listOf(comment)),
            commentsFetchedCount = 1
        )
        assertEquals(1, bundle.commentsByPost["post_abc"]?.size)
        assertEquals("cmt_101", bundle.commentsByPost["post_abc"]?.first()?.id)

        val clientSource = listOf(
            java.io.File("app/src/main/java/com/example/data/supabase/MomiSupabaseClient.kt"),
            java.io.File("src/main/java/com/example/data/supabase/MomiSupabaseClient.kt")
        ).firstOrNull { it.exists() }?.readText().orEmpty()
        assertTrue(clientSource.contains("internal fun parseCommentsByPost("))
        assertTrue(clientSource.contains("""postId = o.optString("post_id")"""))

        val backendSource = listOf(
            java.io.File("app/src/main/java/com/example/data/supabase/SupabasePrimaryBackend.kt"),
            java.io.File("src/main/java/com/example/data/supabase/SupabasePrimaryBackend.kt")
        ).firstOrNull { it.exists() }?.readText().orEmpty()
        assertTrue(backendSource.contains("suspend fun deleteComment("))
        assertTrue(backendSource.contains("""client.deleteRows("comments""""))

        val vmSource = listOf(
            java.io.File("app/src/main/java/com/example/ui/viewmodel/MomiViewModel.kt"),
            java.io.File("src/main/java/com/example/ui/viewmodel/MomiViewModel.kt")
        ).firstOrNull { it.exists() }?.readText().orEmpty()
        assertTrue(vmSource.contains("val commentsByPost: StateFlow<Map<String, List<Comment>>>"))
        assertTrue(vmSource.contains("fun deleteComment(postId: String, comment: Comment)"))
        assertTrue(vmSource.contains("if (comment.userId != currentUserId) return"))
    }

    @Test
    fun realtimeClientJoinRejectionSchedulesReconnectInsteadOfStalling() {
        val rt = SupabaseRealtimeClient(
            rawBaseUrl = "https://example.supabase.co",
            rawAnonKey = "sb_publishable_1234567890abcdef"
        )
        val sentFrames = mutableListOf<String>()
        val fakeSocket = object : okhttp3.WebSocket {
            override fun request(): okhttp3.Request = okhttp3.Request.Builder().url("https://example.supabase.co").build()
            override fun queueSize(): Long = 0L
            override fun send(text: String): Boolean {
                sentFrames.add(text)
                return true
            }
            override fun send(bytes: okio.ByteString): Boolean = true
            override fun close(code: Int, reason: String?): Boolean = true
            override fun cancel() {}
        }
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined + kotlinx.coroutines.Job())
        rt.attachSocketForTesting(fakeSocket, scope)

        // First phx_reply error triggers wildcard fallback join send
        rt.handleIncomingMessage(
            fakeSocket,
            """{"topic":"realtime:public","event":"phx_reply","payload":{"status":"error","response":{"reason":"unauthorized"}}}"""
        )
        assertEquals(1, sentFrames.size)

        // Second phx_reply error schedules reconnect instead of hanging in CONNECTING
        rt.handleIncomingMessage(
            fakeSocket,
            """{"topic":"realtime:public","event":"phx_reply","payload":{"status":"error","response":{"reason":"still unauthorized"}}}"""
        )
        assertEquals(
            com.example.data.supabase.SupabaseRealtimeConnectionState.RECONNECTING,
            rt.connectionState.value.state
        )
        rt.disconnect()
    }

    @Test
    fun appVersionMatchesConfigAndUpdateUrlsPointToMomiRepo() {
        assertNull(
            com.example.util.AppUpdateChecker.evaluateSupabaseConfigUpdate(
                config = com.example.data.model.AdMonetizationConfig(latestVersionName = "2.3"),
                isPlayStoreInstall = false
            )
        )
        val futureUpdate = com.example.util.AppUpdateChecker.evaluateSupabaseConfigUpdate(
            config = com.example.data.model.AdMonetizationConfig(latestVersionName = "2.4"),
            isPlayStoreInstall = false
        )
        assertNotNull(futureUpdate)
        assertTrue(futureUpdate!!.downloadUrl.contains("moosvi5/MOMI"))
        assertTrue(com.example.util.MomiLinks.ANDROID_APK_URL.contains("moosvi5/MOMI"))
    }

    @Test
    fun videoAspectRatioAndMomiLinkFormattingWork() {
        val videoSquare = Post(mediaType = "VIDEO", aspectRatio = "1:1")
        val videoWide = Post(mediaType = "VIDEO", aspectRatio = "16:9")
        val videoTall = Post(mediaType = "VIDEO", aspectRatio = "9:16")
        val videoPortrait = Post(mediaType = "VIDEO", aspectRatio = "4:5")

        assertEquals(0.85f, videoSquare.numericAspectRatio, 0.001f)
        assertEquals(16f / 9f, videoWide.numericAspectRatio, 0.01f)
        assertEquals(0.72f, videoTall.numericAspectRatio, 0.001f)
        assertEquals(0.8f, videoPortrait.numericAspectRatio, 0.001f)

        assertEquals(
            "16:9",
            com.example.util.MediaAssets.detectVideoAspectRatioLabel(
                com.example.util.VideoSourceMetadata(widthPx = 1920, heightPx = 1080, rotationDegrees = 0)
            )
        )
        assertEquals(
            "9:16",
            com.example.util.MediaAssets.detectVideoAspectRatioLabel(
                com.example.util.VideoSourceMetadata(widthPx = 1920, heightPx = 1080, rotationDegrees = 90)
            )
        )
        assertEquals(
            "https://moosvi5.github.io/MOMI/?post=post_abc_123",
            com.example.util.MomiLinks.buildPostShareUrl("post_abc_123")
        )
        assertEquals(
            "https://moosvi5.github.io/MOMI/?user=aria.studio",
            com.example.util.MomiLinks.buildProfileShareUrl("@aria.studio")
        )
    }

    @Test
    fun adaptiveVideoCompressionFitsBelowFreeTierLimitAndRetries413() {
        val video114s = com.example.util.VideoSourceMetadata(
            widthPx = 1080,
            heightPx = 1920,
            rotationDegrees = 0,
            frameRateFps = 30f,
            bitrateBps = 4_200_000L,
            durationMs = 114_000L,
            mimeType = "video/avc",
            fileSizeBytes = 59_873_689L, // ~57.1 MB
            fileExtension = "mp4"
        )
        val est114s = com.example.util.MediaAssets.estimateVideoOptimization(video114s)
        assertTrue(est114s.willTranscode)
        assertEquals(720, est114s.targetWidthPx)
        assertEquals(1280, est114s.targetHeightPx)
        assertTrue(est114s.estimatedOutputBytes < com.example.util.MediaAssets.SAFE_FREE_TIER_UPLOAD_BYTES)

        val retryPlan = com.example.util.MediaAssets.computeVideoNormalizationPlan(
            meta = video114s,
            maxTargetBytes = com.example.util.MediaAssets.SAFE_RETRY_UPLOAD_BYTES
        )
        assertTrue(retryPlan.shouldTranscode)
        assertTrue(retryPlan.targetShortEdgePx <= 720)
        assertTrue(retryPlan.targetBitrateBps < com.example.util.MediaAssets.NORMALIZED_DEFAULT_VIDEO_BITRATE)
    }

    @Test
    fun customVideoAndStoryFiltersProduceEffectsAndSchemas() {
        assertEquals(18, com.example.util.MediaAssets.postFilterOptions.size)
        assertEquals(8, com.example.util.MediaAssets.postFilterOptions.count { it.isVideoSignature })
        assertNull(com.example.util.MediaAssets.colorFilterForTag("NONE"))
        assertNull(com.example.util.MediaAssets.colorFilterForEdit("NONE", brightness = 0f, contrast = 1f, warmth = 0f))
        assertTrue(com.example.util.MediaAssets.videoEffectsForFilter("NONE", brightness = 0f, contrast = 1f, warmth = 0f).isEmpty())

        val signatureTags = listOf("TEAL_ORANGE", "SUNSET", "CYBER", "EMERALD", "ROSE", "MATTE_FILM", "DREAMY", "VHS")
        com.example.util.MediaAssets.postFilterOptions
            .filter { it.tag != "NONE" }
            .forEach { option ->
                assertNotNull("Expected ColorFilter for ${option.tag}", com.example.util.MediaAssets.colorFilterForTag(option.tag))
                assertTrue(
                    "Expected ParticlePreset for ${option.tag}",
                    option.particlePreset != com.example.util.MomiVideoEffects.FilterParticlePreset.NONE
                )
                assertEquals(
                    option.particlePreset,
                    com.example.util.MediaAssets.particlePresetForFilter(option.tag)
                )
                val previewEffects = com.example.util.MediaAssets.videoEffectsForFilter(option.tag, includeParticles = false)
                assertTrue("Expected Media3 Effect for ${option.tag}", previewEffects.isNotEmpty())
                val exportEffects = com.example.util.MediaAssets.videoEffectsForFilter(option.tag, includeParticles = true)
                assertTrue("Expected Media3 export Effect with particles for ${option.tag}", exportEffects.size == 2)
                if (option.tag in signatureTags) {
                    assertTrue("Expected signature flag for ${option.tag}", option.isVideoSignature)
                }
            }

        assertEquals(
            com.example.util.MomiVideoEffects.FilterParticlePreset.NONE,
            com.example.util.MediaAssets.particlePresetForFilter("NONE")
        )
        assertEquals(2, com.example.util.MediaAssets.videoEffectsForFilter("TEAL_ORANGE").size)
        assertEquals(2, com.example.util.MediaAssets.videoEffectsForFilter("VHS").size)
        assertEquals(2, com.example.util.MediaAssets.videoEffectsForFilter("CYBER").size)
        assertTrue(com.example.util.MediaAssets.videoEffectsForFilter("NONE", brightness = 0.12f, contrast = 1.15f, warmth = -0.15f).isNotEmpty())

        val starlightSeeds = com.example.ui.components.ParticleOverlayEngine.generateSeeds(
            com.example.util.MomiVideoEffects.FilterParticlePreset.STARLIGHT,
            count = 20
        )
        assertEquals(20, starlightSeeds.size)
        assertTrue(starlightSeeds.all { it.x0 in 0f..1f && it.y0 in 0f..1f })
        assertEquals(0.25f, com.example.ui.components.ParticleOverlayEngine.wrapUnit(-0.75f), 0.001f)
        assertEquals(0.25f, com.example.ui.components.ParticleOverlayEngine.wrapUnit(1.25f), 0.001f)

        val colMajor = com.example.util.MomiVideoEffects.toColumnMajor4x4(
            floatArrayOf(
                1f, 0f, 0f, 0f, 25.5f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, -25.5f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        assertEquals(0.1f, colMajor[12], 0.001f)
        assertEquals(-0.1f, colMajor[14], 0.001f)
        assertEquals(1f, colMajor[15], 0.001f)

        val schemaSql = listOf(
            java.io.File("supabase/schema.sql"),
            java.io.File("../supabase/schema.sql")
        ).first { it.exists() }.readText()
        val syncSql = listOf(
            java.io.File("supabase/enable_sync.sql"),
            java.io.File("../supabase/enable_sync.sql")
        ).first { it.exists() }.readText()
        val webJs = listOf(
            java.io.File("docs/app.js"),
            java.io.File("../docs/app.js")
        ).first { it.exists() }.readText()
        val webCss = listOf(
            java.io.File("docs/styles.css"),
            java.io.File("../docs/styles.css")
        ).first { it.exists() }.readText()

        assertTrue(webJs.contains("setupParticleOverlays"))
        assertTrue(webJs.contains("FilterParticleLabels"))
        assertTrue(webCss.contains(".momi-particle-canvas"))

        signatureTags.forEach { tag ->
            assertTrue("Missing $tag in supabase/schema.sql", schemaSql.contains("'$tag'"))
            assertTrue("Missing $tag in supabase/enable_sync.sql", syncSql.contains("'$tag'"))
            assertTrue("Missing $tag in docs/app.js", webJs.contains(tag))
            assertTrue("Missing CSS .filter-$tag in docs/styles.css", webCss.contains(".filter-$tag"))
        }
    }
}


