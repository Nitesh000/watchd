package app.watchd.core.di

import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AuthPreferences

/** AniList's token, in its own DataStore file so signing out of Trakt doesn't touch it. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AniListAuthPreferences

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
