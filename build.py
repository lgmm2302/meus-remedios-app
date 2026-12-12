#!/usr/bin/env python3
"""Compila o APK sem Gradle: baixa android.jar e build-tools de dl.google.com, depois javac + d8 + aapt2 + apksigner."""
import os, re, subprocess, sys, urllib.request, zipfile, shutil, glob
ROOT=os.path.dirname(os.path.abspath(__file__)); SDK=os.path.join(ROOT,'sdk'); OUT=os.path.join(ROOT,'build'); APP=os.path.join(ROOT,'app')
REPO='https://dl.google.com/android/repository/'
def get(url,dest):
    if os.path.exists(dest): return dest
    print('baixando',url); urllib.request.urlretrieve(url,dest); return dest
def sh(*a): print('+',' '.join(a)); subprocess.run(a,check=True)
AH=os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT')
if AH and os.path.exists(AH+'/platforms/android-34/android.jar'):
    BT=AH+'/build-tools/34.0.0'; JAR=AH+'/platforms/android-34/android.jar'
else:
  os.makedirs(SDK,exist_ok=True)
  xml=urllib.request.urlopen(REPO+'repository2-1.xml').read().decode()
  def pkg(path):
      m=re.search(r'<remotePackage path="%s">(.*?)</remotePackage>'%re.escape(path),xml,re.S); blk=m.group(1)
      for a in re.findall(r'<archive>(.*?)</archive>',blk,re.S):
          if '<host-os>' not in a or '<host-os>linux</host-os>' in a: return re.search(r'<url>(.*?)</url>',a).group(1)
  for path,name in [('platforms;android-34','platform'),('build-tools;34.0.0','bt')]:
      d=os.path.join(SDK,name)
      if not os.path.isdir(d):
          z=get(REPO+pkg(path),os.path.join(SDK,name+'.zip')); tmp=d+'_x'; zipfile.ZipFile(z).extractall(tmp)
          os.rename(os.path.join(tmp,os.listdir(tmp)[0]),d); shutil.rmtree(tmp)
  BT=os.path.join(SDK,'bt'); JAR=os.path.join(SDK,'platform','android.jar')
for f in glob.glob(BT+'/*'):
    try: os.chmod(f,0o755)
    except OSError: pass
shutil.rmtree(OUT,ignore_errors=True); os.makedirs(OUT+'/classes'); os.makedirs(OUT+'/dex')
sh(BT+'/aapt2','compile','--dir',APP+'/res','-o',OUT+'/res.zip')
sh(BT+'/aapt2','link','-I',JAR,'--manifest',APP+'/AndroidManifest.xml','-A',APP+'/assets','-o',OUT+'/base.apk',OUT+'/res.zip','--java',OUT+'/gen','--auto-add-overlay')
srcs=glob.glob(APP+'/src/**/*.java',recursive=True)+glob.glob(OUT+'/gen/**/*.java',recursive=True)
sh('javac','--release','11','-classpath',JAR,'-d',OUT+'/classes',*srcs)
sh(BT+'/d8','--release','--min-api','26','--lib',JAR,'--output',OUT+'/dex',*glob.glob(OUT+'/classes/**/*.class',recursive=True))
shutil.copy(OUT+'/base.apk',OUT+'/u.apk')
with zipfile.ZipFile(OUT+'/u.apk','a') as z: z.write(OUT+'/dex/classes.dex','classes.dex')
sh(BT+'/zipalign','-f','-p','4',OUT+'/u.apk',OUT+'/a.apk')
ks=os.path.join(ROOT,'chave.jks')
if not os.path.exists(ks):
    sh('keytool','-genkeypair','-keystore',ks,'-storepass','meusremedios','-keypass','meusremedios','-alias','app','-keyalg','RSA','-keysize','2048','-validity','10000','-dname','CN=Meus Remedios')
sh(BT+'/apksigner','sign','--ks',ks,'--ks-pass','pass:meusremedios','--key-pass','pass:meusremedios','--out',os.path.join(ROOT,'Meus Remedios.apk'),OUT+'/a.apk')
print('APK pronto: Meus Remedios.apk')
