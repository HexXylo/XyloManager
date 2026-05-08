package frb.xylo.server.shell

import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.Parcel
import frb.xylo.api.Xylo
import frb.xylo.server.ServerConstants
import frb.xylo.shared.XyloApiConstant

object ShellBinderRequestHandler {

    fun handleRequest(context: Context, intent: Intent): Boolean {
        if (intent.action != ServerConstants.REQUEST_BINDER_AXRUNTIME) {
            return false
        }

        val binder = intent.getBundleExtra("data")?.getBinder("binder") ?: return false
        val xyloBinder = Xylo.getBinder()
//        if (xyloBinder == null) {
//            LOGGER.w("Binder not received or XyloManager service not running")
//        }

        val data = Parcel.obtain()
        return try {
            data.writeStrongBinder(xyloBinder)
            data.writeLong(XyloApiConstant.server.VERSION_CODE)
            data.writeString(context.applicationInfo.nativeLibraryDir)
            binder.transact(1, data, null, IBinder.FLAG_ONEWAY)
            true
        } catch (e: Throwable) {
            e.printStackTrace()
            false
        } finally {
            data.recycle()
        }
    }
}
