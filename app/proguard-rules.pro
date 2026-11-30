# Regras ProGuard/R8 do app.
#
# Regras específicas das libs vêm embutidas nos AARs (consumer rules) de
# Retrofit, OkHttp, kotlinx.serialization, Hilt, Room, WorkManager e Glance.

-keepclassmembers public class * extends androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}
