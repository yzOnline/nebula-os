[app]
title = 星云 OS
package.name = nebulaos
package.domain = com.nebula
source.dir = .
source.include_exts = py,png,jpg,ttf,txt
source.exclude_dirs = bin, .buildozer
version = 0.1.0
requirements = python3==3.12.8,hostpython3==3.12.8,kivy==2.3.1,pyjnius==1.9.0
orientation = all
fullscreen = 1
icon.filename = %(source.dir)s/assets/icon.png
presplash.filename = %(source.dir)s/assets/icon.png
android.presplash_color = #0d1420
android.permissions = WAKE_LOCK
android.api = 33
android.minapi = 24
android.ndk = 25b
android.archs = arm64-v8a
android.allow_backup = True
android.accept_sdk_license = True
p4a.branch = develop
