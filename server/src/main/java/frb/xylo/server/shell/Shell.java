package frb.xylo.server.shell;

import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.IBinder;

import frb.xylo.api.Xylo;
import frb.xylo.shared.XyloApiConstant;
import rikka.rish.Rish;
import rikka.rish.RishConfig;

public class Shell extends Rish {

    public static void main(String[] args, String packageName, IBinder binder, Handler handler) {
        RishConfig.init(binder, XyloApiConstant.server.BINDER_DESCRIPTOR, 30000);
        Xylo.onBinderReceived(binder, packageName);
        Xylo.addBinderReceivedListenerSticky(() -> {
            handler.post(() -> new Shell().start(args));
        });
    }

    @Override
    public void requestPermission(Runnable onGrantedRunnable) {
        if (Xylo.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            onGrantedRunnable.run();
        } else if (Xylo.shouldShowRequestPermissionRationale()) {
            System.err.println("Permission denied");
            System.err.flush();
            System.exit(1);
        } else {
            Xylo.addRequestPermissionResultListener(new Xylo.OnRequestPermissionResultListener() {
                @Override
                public void onRequestPermissionResult(int requestCode, int grantResult) {
                    Xylo.removeRequestPermissionResultListener(this);

                    if (grantResult == PackageManager.PERMISSION_GRANTED) {
                        onGrantedRunnable.run();
                    } else {
                        System.err.println("Permission denied");
                        System.err.flush();
                        System.exit(1);
                    }
                }
            });
            Xylo.requestPermission(0);
        }
    }
}
