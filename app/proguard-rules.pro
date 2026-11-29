# Regras ProGuard/R8 do app.
#
# Regras específicas dos libs vêm embutidas nos AARs (consumer rules) de
# Retrofit, OkHttp, kotlinx.serialization, Hilt, Room, WorkManager e Glance.
# As anotações do error-prone são referenciadas pelo Tink (via security-crypto)
# mas são compile-only e não embarcam — seguro silenciar:
-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue
-dontwarn com.google.errorprone.annotations.CheckReturnValue
-dontwarn com.google.errorprone.annotations.Immutable
-dontwarn com.google.errorprone.annotations.RestrictedApi
