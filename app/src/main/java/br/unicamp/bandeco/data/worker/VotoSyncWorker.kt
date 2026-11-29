package br.unicamp.bandeco.data.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf

fun interface VotoSyncHandler {
    suspend fun execute(context: Context, mealId: String?): ListenableWorker.Result
}

/**
 * Worker de reenvio para votos otimistas (PUT/DELETE /voto) feitos offline.
 */
class VotoSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val mealId = inputData.getString(KEY_MEAL_ID)
        return handler?.execute(applicationContext, mealId) ?: Result.success()
    }

    companion object {
        const val KEY_MEAL_ID = "meal_id"
        private const val UNIQUE_WORK = "voto_sync_pending"

        @Volatile
        var handler: VotoSyncHandler? = null

        fun enfileirar(context: Context, mealId: String? = null) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<VotoSyncWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf(KEY_MEAL_ID to mealId))
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
