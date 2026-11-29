package tgx.extension.foss

import android.app.Application
import android.content.Context
import tgx.bridge.DeviceTokenRetriever
import tgx.bridge.Extension
import tgx.extension.foss.FossNotificationService.FossDeviceTokenRetriever

object TelegramXExtension : Extension("foss") {
  override fun createNewTokenRetriever(context: Context): DeviceTokenRetriever? {
    return FossDeviceTokenRetriever()
  }

  override fun configure(application: Application, deviceTokenRetriever: DeviceTokenRetriever) {
    // FOSS notification service is self-contained
  }
}