package br.unicamp.bandeco.di

import br.unicamp.bandeco.core.datastore.ConfiguracoesRepository
import br.unicamp.bandeco.data.remote.GitHubReleaseApi
import br.unicamp.bandeco.data.repository.CameraRepository
import br.unicamp.bandeco.data.repository.CardRepository
import br.unicamp.bandeco.data.repository.MenuRepository
import br.unicamp.bandeco.data.repository.RatingRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Entrada única para consumidores sem injeção direta (Workers, Glance Widget, etc.). */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AppEntryPoint {
    fun configuracoesRepository(): ConfiguracoesRepository
    fun menuRepository(): MenuRepository
    fun cameraRepository(): CameraRepository
    fun cardRepository(): CardRepository
    fun ratingRepository(): RatingRepository
    fun gitHubReleaseApi(): GitHubReleaseApi
}
