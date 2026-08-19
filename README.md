# PeerMesh

Децентрализованный P2P-мессенджер для Android (Kotlin, minSdk 23, targetSdk 34).

## Что внутри

- Foreground Service + ServerSocket на порту 4545 (настраивается в `IdentityStore`).
- AES-256-GCM шифрование каждого пакета. Ключ устройства хранится в `EncryptedSharedPreferences`.
- Текст + медиа (фото/видео из галереи через `ACTION_GET_CONTENT`).
- Локальная SQLite для контактов и сообщений.
- Никаких внешних серверов: всё работает по прямому IP:порт.

## Сборка APK

1. Установить **Android Studio Hedgehog (2023.1.1)** или новее.
2. **JDK 17** (идёт в комплекте со Studio).
3. Открыть папку проекта в Studio: `File → Open → PeerMesh`.
4. Дождаться синхронизации Gradle (студия сама скачает SDK и зависимости).
5. **Build → Build Bundle(s) / APK(s) → Build APK(s)** → готовый `app-debug.apk`
   появится в `app/build/outputs/apk/debug/`.
6. Кинуть на телефон, разрешить установку из неизвестных источников, поставить.

> Для release-сборки нужен свой keystore — Android Studio спросит при `Generate Signed APK`.

## Использование

1. При первом запуске задаёшь свой **username**.
2. На главном экране тап **+** → добавить контакт: username друга, его **IP** в твоей сети
   (например, `192.168.1.42`) и **порт** (по умолчанию 4545).
3. Оба телефона должны быть в одной локальной сети (или вообще иметь прямую IP-видимость —
   NAT/файрвол между ними не пройдут).
4. Открываешь чат, шлёшь текст или жмёшь 📎 и выбираешь фото/видео из галереи.

## Заметки про безопасность

- Сейчас шифрование симметричное: ключ один на устройство, и оба конца должны иметь
  один и тот же ключ. Для LAN-демо это допустимо (ключ генерируется при первом запуске и
  хранится локально), но для реальной переписки нужно подключать обмен ключами (X3DH / Noise).
- APK подписывается debug-ключом. Перед публикацией — сгенерируй свой.
- Foreground Service может быть остановлен системой на некоторых прошивках (MIUI, Huawei и т.п.)
  из-за агрессивной battery optimization. Это ограничение ОС, не кодовая ошибка.

## Структура

```
app/src/main/
  AndroidManifest.xml
  java/com/peermesh/app/
    PeerMeshApp.kt              # Application + notif channel
    crypto/Crypto.kt            # AES-GCM
    data/
      Models.kt                 # Contact, Message, SQLite helper
      IdentityStore.kt          # username, port, device key (EncryptedSharedPreferences)
    net/
      Protocol.kt               # wire format
      MeshServer.kt             # принимает входящие
      MeshClient.kt             # шлёт исходящие
    service/MeshService.kt      # Foreground Service
    ui/
      SplashActivity.kt
      ProfileActivity.kt
      ChatListActivity.kt
      ChatActivity.kt
      AddContactActivity.kt
    util/MimeUtil.kt
  res/
    layout/*.xml
    values/{strings,colors,themes}.xml
    drawable/*.xml
    menu/menu_chat_list.xml
    xml/file_paths.xml
    mipmap-*/ic_launcher.xml
```

## Лицензия

MIT, делай что хочешь.
