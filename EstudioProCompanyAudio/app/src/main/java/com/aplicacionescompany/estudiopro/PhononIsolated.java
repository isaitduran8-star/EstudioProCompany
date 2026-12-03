package com.aplicacionescompany.estudiopro;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Runs native Phonon synthesis in a dedicated Android process so SIGILL/SIGSEGV cannot kill the editor. */
final class PhononIsolated {
    private PhononIsolated() {}
    private static final String DESCRIPTOR="com.aplicacionescompany.estudiopro.IPhononWorker";
    private static final int TRANSACTION_GENERATE=IBinder.FIRST_CALL_TRANSACTION;
    private static final int TRANSACTION_PING=IBinder.FIRST_CALL_TRANSACTION+1;

    static String cpuDiagnostic(){
        String abi=android.os.Build.SUPPORTED_ABIS==null?"desconocida":java.util.Arrays.toString(android.os.Build.SUPPORTED_ABIS);
        String features="";
        try(java.io.BufferedReader r=new java.io.BufferedReader(new java.io.FileReader("/proc/cpuinfo"))){String line;while((line=r.readLine())!=null){String lo=line.toLowerCase(java.util.Locale.ROOT);if(lo.startsWith("features")||lo.startsWith("flags")){features=line.substring(line.indexOf(':')+1).trim().toLowerCase(java.util.Locale.ROOT);break;}}}catch(Exception ignored){}
        if(!abi.toLowerCase(java.util.Locale.ROOT).contains("arm64-v8a"))return "El runtime Phonon de esta versión solo está incluido para arm64-v8a. Arquitecturas detectadas: "+abi;
        boolean dotprod=features.contains("asimddp")||features.contains("dotprod");
        boolean fp16=features.contains("asimdhp")||features.contains("fphp")||features.contains("fp16");
        if(!features.isEmpty()&&(!dotprod||!fp16))return "El procesador no anuncia las instrucciones ARM requeridas por la biblioteca Phonon incluida (dotprod y FP16). Esta app protegida evitará llamar al motor para que Android no cierre toda la aplicación. Arquitectura: "+abi+". Dotprod: "+dotprod+"; FP16: "+fp16+".";
        return "Arquitectura: "+abi+". Instrucciones ARM leídas: "+(features.isEmpty()?"Android no las expone en /proc/cpuinfo; se probará el motor en un proceso aislado.":features);
    }

    static void generate(Context context,String voice,String text,File output,PhononLocal.Progreso progress)throws Exception{
        String cpu=cpuDiagnostic();
        // The feature list may be absent or incomplete on some Android kernels. Never block solely
        // on /proc/cpuinfo: attempt the call in the isolated worker process. If the native library
        // executes an unsupported instruction, only that worker dies and the editor remains alive.
        Context app=context.getApplicationContext();Intent intent=new Intent(app,PhononWorkerService.class);
        CountDownLatch latch=new CountDownLatch(1);IBinder[] binder={null};ComponentName[] component={null};boolean[] connected={false};
        ServiceConnection conn=new ServiceConnection(){
            @Override public void onServiceConnected(ComponentName name,IBinder service){component[0]=name;binder[0]=service;connected[0]=true;latch.countDown();}
            @Override public void onServiceDisconnected(ComponentName name){binder[0]=null;}
            @Override public void onBindingDied(ComponentName name){binder[0]=null;latch.countDown();}
            @Override public void onNullBinding(ComponentName name){latch.countDown();}
        };
        boolean bound=false;
        try{
            bound=app.bindService(intent,conn,Context.BIND_AUTO_CREATE);
            if(!bound)throw new IOException("Android no pudo iniciar el proceso aislado de Phonon.");
            if(!latch.await(30,TimeUnit.SECONDS)||binder[0]==null)throw new IOException("El proceso aislado de Phonon no respondió al iniciar. "+cpu);
            if(progress!=null)progress.porcentaje(5);
            Parcel data=Parcel.obtain(),reply=Parcel.obtain();
            try{
                data.writeInterfaceToken(DESCRIPTOR);data.writeString(voice);data.writeString(text);data.writeString(output.getAbsolutePath());
                boolean sent;try{sent=binder[0].transact(TRANSACTION_GENERATE,data,reply,0);}catch(RemoteException e){throw crash(cpu,e);}
                if(!sent)throw crash(cpu,new RemoteException("La llamada Binder no llegó al proceso aislado."));
                try{reply.readException();}catch(RuntimeException e){if(!binder[0].isBinderAlive())throw crash(cpu,e);throw new IOException("El motor Phonon informó un error sin cerrar el proceso aislado: "+e.getMessage()+"\n"+cpu,e);}
                if(progress!=null)progress.porcentaje(95);
                if(!output.isFile()||output.length()<44)throw new IOException("Phonon terminó sin crear un WAV válido. "+cpu);
                if(progress!=null)progress.porcentaje(100);
            }finally{data.recycle();reply.recycle();}
        }catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException("Se interrumpió la espera del proceso Phonon. "+cpu,e);}finally{if(bound)try{app.unbindService(conn);}catch(Exception ignored){}}
    }
    private static IOException crash(String diagnostic,Throwable cause){return new IOException("El proceso aislado del motor Phonon se cerró dentro de la biblioteca nativa. Estudio Pro Company permanece protegido. Puede tratarse de incompatibilidad del procesador, del checkpoint o de un fallo del runtime. No se generó el audio. Revisa el nombre/modelo del teléfono y comparte este mensaje para elegir una biblioteca ARM compatible. "+diagnostic,cause);}
}
