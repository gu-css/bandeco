package br.unicamp.bandeco.di

import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class PrefeituraRetrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class CamerasRetrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SistcorpRetrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class BackendRetrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class GitHubRetrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SistcorpOkHttpClient
