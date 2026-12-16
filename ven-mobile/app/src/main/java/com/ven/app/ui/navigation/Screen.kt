package com.ven.app.ui.navigation

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Intro : Screen("intro")

    data object Login : Screen("login")
    data object Register : Screen("register")
    data object ForgotPassword : Screen("forgot_password")
    data object VerifyOtp : Screen("verify_otp")
    data object ResetPassword : Screen("reset_password")

    data object OnboardingInterest : Screen("onboarding_interest")

    data object Home : Screen("home")
    data object Schedule : Screen("schedule")
    data object AiChat : Screen("ai_chat")
    data object Explore : Screen("explore")
    data object Profile : Screen("profile")

    data object PostsFeed : Screen("posts_feed?postId={postId}&userId={userId}") {
        fun createRoute(postId: String = "", userId: String = "") = "posts_feed?postId=$postId&userId=$userId"
    }

    data object UserProfile : Screen("user_profile/{userId}") {
        fun createRoute(userId: String) = "user_profile/$userId"
    }

    data object CreatePost : Screen("create_post")
    data object EditPost : Screen("edit_post/{postId}") {
        fun createRoute(postId: String) = "edit_post/$postId"
    }
    data object EditExhibit : Screen("edit_exhibit/{exhibitId}") {
        fun createRoute(exhibitId: String) = "edit_exhibit/$exhibitId"
    }
    data object CreateExhibitInfo : Screen("create_exhibit_info")
    data object CreateExhibit : Screen("create_exhibit")
    data object CreateExhibitEditor : Screen("create_exhibit_editor/{templateId}?title={title}&description={description}&bannerUrl={bannerUrl}&tipe={tipe}&editRoomId={editRoomId}") {
        fun createRoute(
            templateId: String,
            title: String = "",
            description: String = "",
            bannerUrl: String = "",
            tipe: String = "kecil",
            editRoomId: String = "",
        ): String {
            fun encodeQuery(value: String): String =
                java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

            val encodedTitle = encodeQuery(title)
            val encodedDesc = encodeQuery(description)
            val encodedBanner = encodeQuery(bannerUrl)
            val encodedTipe = encodeQuery(tipe)
            val encodedEditRoomId = encodeQuery(editRoomId)
            val base = "create_exhibit_editor/$templateId?title=$encodedTitle&description=$encodedDesc&bannerUrl=$encodedBanner&tipe=$encodedTipe"
            return if (editRoomId.isNotBlank()) "$base&editRoomId=$encodedEditRoomId" else base
        }
    }

    data object ViewExhibit : Screen("view_exhibit/{exhibitId}?roomId={roomId}") {
        /** [roomId] diisi untuk membuka ruangan privat (room-dto ruangan, bukan pameran). */
        fun createRoute(exhibitId: String, roomId: Int? = null): String {
            val base = "view_exhibit/$exhibitId"
            return if (roomId != null) "$base?roomId=$roomId" else base
        }
    }
    data object RequestMeeting : Screen("request_meeting/{postId}") {
        fun createRoute(postId: String) = "request_meeting/$postId"
    }

    data object Settings : Screen("settings")
    data object SettingsProfile : Screen("settings/profile")
    data object SettingsEmail : Screen("settings/email")
    data object SettingsVerifyEmail : Screen("settings/verify_email/{email}") {
        fun createRoute(email: String) = "settings/verify_email/$email"
    }
    data object SettingsPassword : Screen("settings/password")
    data object SettingsTheme : Screen("settings/theme")
    data object SettingsLanguage : Screen("settings/language")
    data object SettingsAccountStatus : Screen("settings/account_status")
    data object SettingsHistory : Screen("settings/history")
    data object Notifications : Screen("notifications")
    data object SettingsPrivacy : Screen("settings/privacy")
    data object SettingsHelp : Screen("settings/help")
}
