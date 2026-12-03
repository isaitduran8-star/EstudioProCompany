package com.aplicacionescompany.estudiopro;
import java.io.*;
/** Ecualizador de tres bandas sencillo para el PCM estéreo interno; aplica limitación suave de muestra. */
final class AudioEcualizador{
 private AudioEcualizador(){}
 static void aplicar(File in,File out,int preset,Audio.Progreso p,Audio.Cancelado c)throws Exception{
  if(preset==0){try(InputStream src=new BufferedInputStream(new FileInputStream(in));OutputStream dst=new BufferedOutputStream(new FileOutputStream(out))){byte[] b=new byte[65536];int n;long done=0;while((n=src.read(b))!=-1){if(c!=null&&c.si())throw new Audio.Cancelacion();dst.write(b,0,n);done+=n;if(p!=null)p.porcentaje((int)Math.min(100,done*100/Math.max(1,in.length())));}}return;}
  double bassDb=0,trebleDb=0;switch(preset){case 1:bassDb=6;break;case 2:trebleDb=6;break;case 3:bassDb=-3;trebleDb=3;break;case 4:bassDb=4;trebleDb=4;break;case 5:bassDb=-6;trebleDb=-3;break;}
  double bass=Math.pow(10,bassDb/20)-1,treble=Math.pow(10,trebleDb/20)-1;double alpha=Math.exp(-2*Math.PI*250/Audio.HZ);double[] low={0,0};long total=in.length()/Audio.BYTES_MARCO,done=0;short[] samples=new short[8192*2];out.delete();
  try(Audio.Lector reader=new Audio.Lector(in);OutputStream os=new BufferedOutputStream(new FileOutputStream(out),1<<16)){
   int n;while((n=reader.leer(samples,0,8192))>0){if(c!=null&&c.si())throw new Audio.Cancelacion();for(int i=0;i<n;i++){for(int ch=0;ch<2;ch++){int ix=i*2+ch;double x=samples[ix];low[ch]=(1-alpha)*x+alpha*low[ch];double y=x+bass*low[ch]+treble*(x-low[ch]);double lim=32760*Math.tanh(y/32760.0);samples[ix]=(short)Math.max(-32768,Math.min(32767,Math.round(lim)));}}byte[] b=new byte[n*Audio.BYTES_MARCO];for(int k=0;k<n*2;k++){short v=samples[k];b[k*2]=(byte)v;b[k*2+1]=(byte)(v>>8);}os.write(b);done+=n;if(p!=null)p.porcentaje((int)Math.min(100,done*100/Math.max(1,total)));}
  }catch(Exception e){out.delete();throw e;}if(p!=null)p.porcentaje(100);
 }
}
