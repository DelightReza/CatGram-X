package tgx.extension

import android.app.Application
import android.content.Context
import tgx.bridge.DeviceTokenRetriever
import tgx.bridge.Extension
import tgx.extension.foss.FossDeviceTokenRetriever

object TelegramXExtension : Extension("foss") {
    override fun createNewTokenRetriever(context: Context): DeviceTokenRetriever? {
        val retriever = FossDeviceTokenRetriever()
        return if (retriever.initialize(context)) {
            retriever
        } else {
            null
        }
    }

    override fun configure(application: Application, deviceTokenRetriever: DeviceTokenRetriever) {
        // FOSS push service configuration handled by FossExtension
    }
}