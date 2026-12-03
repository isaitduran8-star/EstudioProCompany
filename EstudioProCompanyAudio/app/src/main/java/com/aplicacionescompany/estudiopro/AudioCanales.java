package com.aplicacionescompany.estudiopro;
import java.io.*;
/** Modos simples de canal para PCM estéreo de trabajo. */
final class AudioCanales {
 private AudioCanales(){}
 static void aplicar(File in,File out,int modo,Audio.Progreso p,Audio.Cancelado c)throws Exception{
  out.delete();long total=in.length()/Audio.BYTES_MARCO,done=0;byte[] b=new byte[65536];
  try(InputStream src=new BufferedInputStream(new FileInputStream(in));OutputStream dst=new BufferedOutputStream(new FileOutputStream(out),65536)){
   int n;while((n=src.read(b))!=-1){if(c!=null&&c.si())throw new Audio.Cancelacion();int usable=n-n%4;
    for(int i=0;i<usable;i+=4){short l=(short)((b[i]&255)|(b[i+1]<<8)),r=(short)((b[i+2]&255)|(b[i+3]<<8));short a=l,z=r;
     if(modo==0){short m=(short)(((int)l+(int)r)/2);a=m;z=m;}else if(modo==1)z=l;else if(modo==2)a=r;else if(modo==3){a=r;z=l;}
     b[i]=(byte)a;b[i+1]=(byte)(a>>8);b[i+2]=(byte)z;b[i+3]=(byte)(z>>8);
    }dst.write(b,0,usable);done+=usable;if(p!=null)p.porcentaje((int)Math.min(100,done*100/Math.max(1,total*4)));
   }
  }catch(Exception e){out.delete();throw e;}
 }
}
