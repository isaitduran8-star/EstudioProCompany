package com.aplicacionescompany.estudiopro;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.widget.Toast;

/** Handles the Android installer confirmation/result; Android, not the app, decides installation. */
public final class UpdateInstallReceiver extends BroadcastReceiver {
    static final String ACTION_UPDATE_INSTALL = "com.aplicacionescompany.estudiopro.ACTION_UPDATE_INSTALL";

    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION_UPDATE_INSTALL.equals(intent.getAction())) return;
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmation;
            if (Build.VERSION.SDK_INT >= 33) {
                confirmation = intent.getParcelableExtra(PackageInstaller.EXTRA_INTENT, Intent.class);
            } else {
                //noinspection deprecation
                confirmation = (Intent) intent.getParcelableExtra(PackageInstaller.EXTRA_INTENT);
            }
            if (confirmation != null) {
                confirmation.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { context.startActivity(confirmation); }
                catch (Exception e) { Toast.makeText(context, "Android pidió confirmar la instalación. Abre Estudio Pro y vuelve a intentar.", Toast.LENGTH_LONG).show(); }
            }
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            Toast.makeText(context, "Estudio Pro Company se actualizó.", Toast.LENGTH_LONG).show();
        } else {
            String message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            if (status == PackageInstaller.STATUS_FAILURE_BLOCKED) {
                Toast.makeText(context, "Android bloqueó la instalación. Permite instalar aplicaciones para Estudio Pro Company y vuelve a intentar.", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(context, "No se instaló la actualización. " + (message == null ? "" : message), Toast.LENGTH_LONG).show();
            }
        }
    }
}
