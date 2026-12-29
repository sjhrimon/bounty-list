#!/bin/bash
# Signs an APK with every signature type, so older and phone-maker installers accept it too. The key is not in this repository.
# use: ci/sign.sh apksigner.jar key-folder unsigned.apk signed.apk
java -jar "$1" sign --ks "$2/bounty-list.jks" --ks-pass "file:$2/password.txt" --ks-key-alias bounty --min-sdk-version 23 \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --out "$4" "$3"
