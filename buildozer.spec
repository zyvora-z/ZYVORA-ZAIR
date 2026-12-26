[app]
title = ZAIR
package.name = zair
package.domain = com.zyvora
source.dir = .
source.include_exts = py,png,jpg,kv,atlas
version = 1.0.0
requirements = python3,kivy,pillow
orientation = portrait
fullscreen = 0
icon.filename = %(source.dir)s/assets/zair_icon.png
presplash.filename = %(source.dir)s/assets/zair_icon.png
android.permissions = WRITE_EXTERNAL_STORAGE
android.api = 33
android.minapi = 23
android.ndk = 25b
android.archs = arm64-v8a
android.accept_sdk_license = True
android.allow_backup = True

[buildozer]
log_level = 2
warn_on_root = 1
