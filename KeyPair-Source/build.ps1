$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
$studio="C:\Program Files\Android\Android Studio"
$env:JAVA_HOME="$studio\jbr"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
$sdk=$env:ANDROID_HOME
if(!$sdk){$sdk=$env:ANDROID_SDK_ROOT}
if(!$sdk){$sdk="$env:LOCALAPPDATA\Android\Sdk"}
$b="$sdk\build-tools\36.0.0"
$lib="$sdk\platforms\android-36\android.jar"
$k="$studio\plugins\Kotlin\kotlinc"
$m="app\src\main"
foreach($required in @("$env:JAVA_HOME\bin\java.exe", "$b\aapt2.exe", $lib, "$k\bin\kotlinc.bat")){if(!(Test-Path -LiteralPath $required)){throw "Required build dependency missing: $required"}}
$d="build\manual"
New-Item -ItemType Directory -Force $d | Out-Null
$d=(Resolve-Path $d).Path
function Invoke-BuildStep { $exe,$paramsList=$args; & $exe @paramsList; if($LASTEXITCODE){throw "$exe failed"} }
$manifest=(Get-Content "$m\AndroidManifest.xml" -Raw).Replace('<manifest ','<manifest package="local.snapkey" android:versionCode="9" android:versionName="1.8" ').Replace('<queries>','<uses-sdk android:minSdkVersion="30" android:targetSdkVersion="36"/><queries>')
Set-Content "$d\AndroidManifest.xml" $manifest -Encoding utf8
Invoke-BuildStep "$b\aapt2.exe" compile --dir "$m\res" -o "$d\res.zip"
Invoke-BuildStep "$b\aapt2.exe" link -I $lib --manifest "$d\AndroidManifest.xml" -o "$d\base.apk" "$d\res.zip"
Invoke-BuildStep "$k\bin\kotlinc.bat" "$m\java" -classpath $lib -jvm-target 1.8 -d "$d\app.jar"
Invoke-BuildStep "$b\d8.bat" --min-api 30 --lib $lib --output $d "$d\app.jar" "$k\lib\kotlin-stdlib.jar"
Invoke-BuildStep jar uf "$d\base.apk" -C $d classes.dex
Invoke-BuildStep "$b\zipalign.exe" -f 4 "$d\base.apk" "$d\aligned.apk"
if(!(Test-Path "$d\debug.jks")){Invoke-BuildStep keytool -genkeypair -keystore "$d\debug.jks" -storepass android -keypass android -alias snap -keyalg RSA -validity 3650 -dname "CN=Snap Debug"}
Invoke-BuildStep "$b\apksigner.bat" sign --ks "$d\debug.jks" --ks-pass pass:android --out "$d\KeyPair.apk" "$d\aligned.apk"
Invoke-BuildStep "$b\apksigner.bat" verify --verbose "$d\KeyPair.apk"
