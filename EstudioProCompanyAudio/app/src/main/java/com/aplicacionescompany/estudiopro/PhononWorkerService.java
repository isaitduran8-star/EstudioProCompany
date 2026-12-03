package com.aplicacionescompany.estudiopro;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

import java.io.File;
import java.io.IOException;

/** All Phonon/JNA/native library activity lives in this crash-isolated process. */
public final class PhononWorkerService extends Service {
    private static final String DESCRIPTOR="com.aplicacionescompany.estudiopro.IPhononWorker";
    private static final int TRANSACTION_GENERATE=IBinder.FIRST_CALL_TRANSACTION;
    private final IBinder binder=new Binder(){
        @Override protected boolean onTransact(int code,Parcel data,Parcel reply,int flags)throws RemoteException{
            if(code==INTERFACE_TRANSACTION){reply.writeString(DESCRIPTOR);return true;}
            if(code!=TRANSACTION_GENERATE)return super.onTransact(code,data,reply,flags);
            data.enforceInterface(DESCRIPTOR);String voice=data.readString(),text=data.readString(),path=data.readString();
            try{
                File output=new File(path);File parent=output.getParentFile();if(parent==null||(!parent.isDirectory()&&!parent.mkdirs()))throw new IOException("No pude preparar el archivo temporal de salida.");
                PhononLocal.speakToWav(PhononWorkerService.this,voice,text,output,null,null);
                reply.writeNoException();return true;
            }catch(Throwable error){
                try{reply.writeException(error instanceof Exception?(Exception)error:new RuntimeException(error));}catch(Throwable ignored){reply.writeNoException();reply.writeString(error.toString());}
                return true;
            }
        }
    };
    @Override public IBinder onBind(Intent intent){return binder;}
}
