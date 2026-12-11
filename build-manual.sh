#!/bin/bash
# Compilação manual (sem Gradle) do Comanda Prazo v4.1 nesta VM: o daemon do
# Gradle não fala com o cliente pelo socket loopback aqui; no Android Studio
# do PC o build normal (./gradlew assembleDebug) funciona. Aqui:
# aapt2 + kotlinc + d8 + zipalign + apksigner, com as bibliotecas do
# repositório Maven local offline (~/workspace/tools/local-maven), incluindo
# o ML Kit de OCR embarcado (assets + libs nativas de todas as ABIs).
# Assina com a chave original do projeto (keystore/comanda-prazo.keystore),
# a mesma da v3/v4.0 da loja — instala por cima sem perder dados.
set -e
export JAVA_HOME=$HOME/workspace/tools/jdk17
export PATH=$JAVA_HOME/bin:$PATH
SDK=$HOME/workspace/tools/android-sdk
BT=$SDK/build-tools/35.0.0
MAVEN=$HOME/workspace/tools/local-maven
PROJ=$(cd "$(dirname "$0")" && pwd)
B=/tmp/comanda-build
rm -rf $B; mkdir -p $B/{aar,res-zips,gen,classes,dex,apk,extra}
STDLIB=$MAVEN/org/jetbrains/kotlin/kotlin-stdlib/1.9.24/kotlin-stdlib-1.9.24.jar
KOTLINC_JAR=$MAVEN/org/jetbrains/kotlin/kotlin-compiler-embeddable/1.9.24/kotlin-compiler-embeddable-1.9.24.jar
TROVE=$MAVEN/org/jetbrains/intellij/deps/trove4j/1.0.20200330/trove4j-1.0.20200330.jar
SCRIPT=$MAVEN/org/jetbrains/kotlin/kotlin-script-runtime/1.9.24/kotlin-script-runtime-1.9.24.jar
ANNOT=$MAVEN/org/jetbrains/annotations/23.0.0/annotations-23.0.0.jar

# 1) Resolve as dependências (core + ML Kit + transitivas) nos POMs locais.
#    Overrides: o Gradle lê os .module e sobe lifecycle p/ 2.6.2 e core-ktx
#    p/ 1.13.1 (os POMs apontam versões antigas); kotlin-stdlib-jdk8/common
#    já vêm dentro do kotlin-stdlib 1.9.24. Mesma lista da v4.0.
python3 - $B/artifacts.txt <<'EOF'
import os, re, sys
import xml.etree.ElementTree as ET
REPO=os.path.expanduser("~/workspace/tools/local-maven")
NS={'m':'http://maven.apache.org/POM/4.0.0'}
def pom_path(g,a,v): return os.path.join(REPO,g.replace('.','/'),a,v,f"{a}-{v}.pom")
def ver_key(v):
    parts=re.split(r'[.\-]',v); k=[]
    for p in parts: k.append((0,int(p),'') if p.isdigit() else (1,0,p))
    return k
roots=[("androidx.core","core","1.13.1"),("com.google.mlkit","text-recognition","16.0.1"),("org.jetbrains.kotlin","kotlin-stdlib","1.9.24")]
selected={}
OVERRIDE={('androidx.lifecycle',a):'2.6.2' for a in ['lifecycle-viewmodel','lifecycle-livedata','lifecycle-livedata-core','lifecycle-process','lifecycle-viewmodel-savedstate','lifecycle-runtime','lifecycle-common']}
OVERRIDE[('androidx.core','core-ktx')]='1.13.1'
EXCLUDE={('org.jetbrains.kotlin','kotlin-stdlib-jdk8'),('org.jetbrains.kotlin','kotlin-stdlib-common'),('org.jetbrains.kotlin','kotlin-stdlib-jdk7')}
queue=list(roots)
# iterate: always expand selected versions; upgrade if newer seen
expanded=set()
while queue:
    g,a,v=queue.pop(0)
    if (g,a) in EXCLUDE: continue
    v=OVERRIDE.get((g,a),v)
    cur=selected.get((g,a))
    if cur and ver_key(cur)>=ver_key(v): 
        v=cur
    else:
        selected[(g,a)]=v
    if (g,a,v) in expanded: continue
    expanded.add((g,a,v))
    p=pom_path(g,a,v)
    if not os.path.exists(p): print("MISSING POM",g,a,v); continue
    root=ET.parse(p).getroot()
    props={}
    pel=root.find('m:properties',NS)
    if pel is not None:
        for c in pel: props[c.tag.split('}')[1]]=c.text or ''
    props.update({'project.version':v,'pom.version':v,'project.groupId':g})
    def sub(s):
        if not s: return s
        return re.sub(r'\$\{([^}]+)\}',lambda m: props.get(m.group(1),m.group(0)),s.strip())
    for d in root.findall('m:dependencies/m:dependency',NS):
        def t(name):
            e=d.find(f'm:{name}',NS); return sub(e.text) if e is not None and e.text else None
        scope=t('scope') or 'compile'
        if scope in ('test','provided','system'): continue
        if t('optional')=='true': continue
        dg,da,dv=t('groupId'),t('artifactId'),t('version')
        if not dv or '$' in dv: print("NO VERSION",g,a,"->",dg,da,dv); continue
        if dv.startswith('[') or dv.startswith('('): dv=re.split(r'[,\)\]]',dv.strip('[()'))[0]
        queue.append((dg,da,dv))
out=open(sys.argv[1],'w')
for (g,a),v in sorted(selected.items()):
    d=os.path.join(REPO,g.replace('.','/'),a,v)
    files=os.listdir(d) if os.path.isdir(d) else []
    art=[f for f in files if f.endswith(('.aar','.jar')) and not f.endswith(('-sources.jar','-javadoc.jar'))]
    assert art, f"sem artefato: {g}:{a}:{v}"
    out.write(os.path.join(d,art[0])+"\n")
    print(g,a,v,art[0])
print(len(selected),"artefatos")
EOF

# 2) Extrai os AARs (classes.jar, libs/*.jar, res/, assets/, jni/)
python3 - $B <<'EOF'
import os, re, shutil, sys, zipfile
B=sys.argv[1]
jars,resdirs,packages=[],[],[]
for line in open(os.path.join(B,"artifacts.txt")):
    path=line.strip()
    if path.endswith(".jar"):
        jars.append(path); continue
    name=os.path.basename(path)[:-4]
    out=os.path.join(B,"aar",name); os.makedirs(out,exist_ok=True)
    with zipfile.ZipFile(path) as z: z.extractall(out)
    cj=os.path.join(out,"classes.jar")
    if os.path.exists(cj): jars.append(cj)
    libdir=os.path.join(out,"libs")
    if os.path.isdir(libdir):
        for f in sorted(os.listdir(libdir)):
            if f.endswith(".jar"): jars.append(os.path.join(libdir,f))
    if os.path.isdir(os.path.join(out,"res")): resdirs.append(os.path.join(out,"res"))
    # assets do ML Kit (modelos de OCR) e libs nativas
    for src,dst in [("assets",os.path.join(B,"extra","assets")),
                    ("jni",os.path.join(B,"extra","lib"))]:
        s=os.path.join(out,src)
        if os.path.isdir(s):
            shutil.copytree(s,dst,dirs_exist_ok=True)
    man=open(os.path.join(out,"AndroidManifest.xml")).read()
    m=re.search(r'package="([^"]+)"',man)
    if m and m.group(1) not in packages: packages.append(m.group(1))
open(os.path.join(B,"jars.txt"),"w").write("\n".join(jars))
open(os.path.join(B,"resdirs.txt"),"w").write("\n".join(resdirs))
open(os.path.join(B,"packages.txt"),"w").write(":".join(packages))
print(f"{len(jars)} jars, {len(resdirs)} res de biblioteca, {len(packages)} pacotes R")
EOF
JARS=$(paste -sd: $B/jars.txt)
EXTRA_PACKAGES=$(cat $B/packages.txt)

# 3) Recursos das bibliotecas + do app (app por último = prioridade)
i=0
while read -r resdir || [ -n "$resdir" ]; do
  i=$((i+1))
  $BT/aapt2 compile --dir "$resdir" -o $B/res-zips/lib-$i.zip
done < $B/resdirs.txt
$BT/aapt2 compile --dir $PROJ/app/src/main/res -o $B/res-zips/app.zip

# 4) Manifest mesclado (igual ao que o Gradle gerou na v4.0, + versão 4.1;
#    já traz INTERNET/ACCESS_NETWORK_STATE das bibliotecas e os providers
#    do ML Kit/startup) e link dos recursos
cat > $B/AndroidManifest.xml <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="com.comandaprazo.app"
    android:versionCode="5"
    android:versionName="4.1" >

    <uses-sdk
        android:minSdkVersion="26"
        android:targetSdkVersion="34" />

    <permission
        android:name="com.comandaprazo.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
        android:protectionLevel="signature" />

    <uses-permission android:name="com.comandaprazo.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" /> <!-- Although the *SdkVersion is captured in gradle build files, this is required for non gradle builds -->
    <!-- <uses-sdk android:minSdkVersion="14"/> -->
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.INTERNET" />

    <application
        android:allowBackup="true"
        android:appComponentFactory="androidx.core.app.CoreComponentFactory"
        android:debuggable="true"
        android:extractNativeLibs="false"
        android:icon="@mipmap/ic_launcher"
        android:label="Comanda Prazo"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:theme="@style/AppTheme" >
        <activity
            android:name="com.comandaprazo.app.MainActivity"
            android:exported="true" >
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />

                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        <activity
            android:name="com.comandaprazo.app.ClientesActivity"
            android:exported="false" />
        <activity
            android:name="com.comandaprazo.app.ClienteFormActivity"
            android:exported="false" />
        <activity
            android:name="com.comandaprazo.app.ClienteDetalheActivity"
            android:exported="false" />
        <activity
            android:name="com.comandaprazo.app.NovoAbastecimentoActivity"
            android:exported="false" />
        <activity
            android:name="com.comandaprazo.app.HistoricoActivity"
            android:exported="false" />
        <activity
            android:name="com.comandaprazo.app.SobreActivity"
            android:exported="false" />

        <!-- Compartilha a foto temporária da comanda com o app de câmera (v4) -->
        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="com.comandaprazo.app.fileprovider"
            android:exported="false"
            android:grantUriPermissions="true" >
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/file_paths" />
        </provider>

        <service
            android:name="com.google.mlkit.common.internal.MlKitComponentDiscoveryService"
            android:directBootAware="true"
            android:exported="false" >
            <meta-data
                android:name="com.google.firebase.components:com.google.mlkit.vision.text.internal.TextRegistrar"
                android:value="com.google.firebase.components.ComponentRegistrar" />
            <meta-data
                android:name="com.google.firebase.components:com.google.mlkit.vision.common.internal.VisionCommonRegistrar"
                android:value="com.google.firebase.components.ComponentRegistrar" />
            <meta-data
                android:name="com.google.firebase.components:com.google.mlkit.common.internal.CommonComponentRegistrar"
                android:value="com.google.firebase.components.ComponentRegistrar" />
        </service>

        <provider
            android:name="com.google.mlkit.common.internal.MlKitInitProvider"
            android:authorities="com.comandaprazo.app.mlkitinitprovider"
            android:exported="false"
            android:initOrder="99" />

        <activity
            android:name="com.google.android.gms.common.api.GoogleApiActivity"
            android:exported="false"
            android:theme="@android:style/Theme.Translucent.NoTitleBar" />

        <meta-data
            android:name="com.google.android.gms.version"
            android:value="@integer/google_play_services_version" />

        <provider
            android:name="androidx.startup.InitializationProvider"
            android:authorities="com.comandaprazo.app.androidx-startup"
            android:exported="false" >
            <meta-data
                android:name="androidx.emoji2.text.EmojiCompatInitializer"
                android:value="androidx.startup" />
            <meta-data
                android:name="androidx.lifecycle.ProcessLifecycleInitializer"
                android:value="androidx.startup" />
            <meta-data
                android:name="androidx.profileinstaller.ProfileInstallerInitializer"
                android:value="androidx.startup" />
        </provider>

        <receiver
            android:name="androidx.profileinstaller.ProfileInstallReceiver"
            android:directBootAware="false"
            android:enabled="true"
            android:exported="true"
            android:permission="android.permission.DUMP" >
            <intent-filter>
                <action android:name="androidx.profileinstaller.action.INSTALL_PROFILE" />
            </intent-filter>
            <intent-filter>
                <action android:name="androidx.profileinstaller.action.SKIP_FILE" />
            </intent-filter>
            <intent-filter>
                <action android:name="androidx.profileinstaller.action.SAVE_PROFILE" />
            </intent-filter>
            <intent-filter>
                <action android:name="androidx.profileinstaller.action.BENCHMARK_OPERATION" />
            </intent-filter>
        </receiver>

        <service
            android:name="com.google.android.datatransport.runtime.backends.TransportBackendDiscovery"
            android:exported="false" >
            <meta-data
                android:name="backend:com.google.android.datatransport.cct.CctBackendFactory"
                android:value="cct" />
        </service>
        <service
            android:name="com.google.android.datatransport.runtime.scheduling.jobscheduling.JobInfoSchedulerService"
            android:exported="false"
            android:permission="android.permission.BIND_JOB_SERVICE" >
        </service>

        <receiver
            android:name="com.google.android.datatransport.runtime.scheduling.jobscheduling.AlarmManagerSchedulerBroadcastReceiver"
            android:exported="false" />
    </application>

</manifest>
XML
$BT/aapt2 link -o $B/apk/base.apk --manifest $B/AndroidManifest.xml \
  --java $B/gen --extra-packages "$EXTRA_PACKAGES" \
  -I $SDK/platforms/android-34/android.jar --auto-add-overlay \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 5 --version-name 4.1 \
  $B/res-zips/lib-*.zip $B/res-zips/app.zip

# 5) R.java das bibliotecas e do app
find $B/gen -name "*.java" > $B/java-sources.txt
javac -encoding UTF-8 -cp $SDK/platforms/android-34/android.jar -d $B/classes @$B/java-sources.txt

# 6) Kotlin do app (inclui CrAds.kt e o scanner ML Kit)
find $PROJ/app/src/main/java -name "*.kt" > $B/kotlin-sources.txt
java -Xmx1536m -cp $KOTLINC_JAR:$STDLIB:$TROVE:$SCRIPT:$ANNOT \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 11 \
  -cp $SDK/platforms/android-34/android.jar:$STDLIB:$ANNOT:$JARS:$B/classes \
  -d $B/classes @$B/kotlin-sources.txt

# 7) Dex (app + bibliotecas; kotlin-stdlib já entra pela lista de jars)
(cd $B/classes && jar cf $B/classes.jar .)
$BT/d8 --release --min-api 26 --lib $SDK/platforms/android-34/android.jar \
  --output $B/dex $B/classes.jar $(cat $B/jars.txt)

# 8) Recursos não-classe dos jars (META-INF/services, *.version,
#    kotlin_builtins, properties) mesclados, como o Gradle faz
python3 - $B $(cat $B/jars.txt) <<'EOF'
import os, sys, zipfile
B, jars = sys.argv[1], sys.argv[2:]
services={}
for jar in jars:
    try: z=zipfile.ZipFile(jar)
    except Exception: continue
    for name in z.namelist():
        if name.endswith("/") or name.endswith(".class"): continue
        if name.startswith("META-INF/") and name.rsplit(".",1)[-1].upper() in ("SF","RSA","DSA","EC"): continue
        if name=="META-INF/MANIFEST.MF": continue
        if name.startswith("META-INF/services/"):
            lines=[l.strip() for l in z.read(name).decode("utf-8","replace").splitlines()]
            services.setdefault(name,[])
            for l in lines:
                if l and not l.startswith("#") and l not in services[name]: services[name].append(l)
            continue
        dest=os.path.join(B,"extra",name)
        if os.path.exists(dest): continue
        os.makedirs(os.path.dirname(dest),exist_ok=True)
        open(dest,"wb").write(z.read(name))
for name,lines in services.items():
    dest=os.path.join(B,"extra",name)
    os.makedirs(os.path.dirname(dest),exist_ok=True)
    open(dest,"w").write("\n".join(lines)+"\n")
    print("service:",name,lines)
EOF

# 9) Monta, alinha e assina com a chave original do projeto.
#    Libs nativas sem compressão (extractNativeLibs=false) + zipalign -p.
cp $B/apk/base.apk $B/apk/unsigned.apk
(cd $B/dex && zip -q $B/apk/unsigned.apk classes*.dex)
(cd $B/extra && zip -qr $B/apk/unsigned.apk . -x "lib/*")
if [ -d $B/extra/lib ]; then
  (cd $B/extra && zip -qr -0 $B/apk/unsigned.apk lib)
fi
$BT/zipalign -f -p 4 $B/apk/unsigned.apk $B/apk/aligned.apk
$BT/apksigner sign --ks $PROJ/keystore/comanda-prazo.keystore \
  --ks-pass "pass:$KEYSTORE_PASSWORD" --key-pass "pass:$KEYSTORE_PASSWORD" \
  --out $B/apk/comanda-prazo-v4-1.apk $B/apk/aligned.apk
$BT/apksigner verify --print-certs $B/apk/comanda-prazo-v4-1.apk
$BT/aapt2 dump badging $B/apk/comanda-prazo-v4-1.apk | head -4
echo "APK OK: $B/apk/comanda-prazo-v4-1.apk"
ls -lh $B/apk/comanda-prazo-v4-1.apk
