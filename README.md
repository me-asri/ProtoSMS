# ProtoSMS

<img src="app/src/main/res/mipmap-xxhdpi/ic_launcher.webp" alt="app icon" width="72" />

**ProtoSMS** is an Xposed module for crafting and sending several types of SMS messages.

<img src="docs/screenshots/protosms-home.webp" alt="home screenshot" width="200" /> <img src="docs/screenshots/protosms-compose.webp" alt="compose screenshot" width="200" />

## Requirements

- Android **11–17**
- **Vector** or **LSPosed**

> **ProtoSMS** has been tested on AOSP-based Android ROMs. Heavily customized ROMs may have
> compatibility issues.

## Usage

1. Download and install the latest version of **ProtoSMS** from the
   [Releases page](https://github.com/me-asri/protosms/releases).
2. In **Vector** or **LSPosed**, enable **ProtoSMS** for **Phone Services** (`com.android.phone`).
3. Reboot or perform a soft reboot.

> It's recommended to reboot after each **ProtoSMS** update.

## Supported SMS Types

- Flash SMS
- Replace SMS
- Silent Ping
- Message-Waiting Indicator
- MMS Notification
- WAP Push
- Raw PDU

> You can craft raw PDUs with tools such as [PDUspy](http://www.nobbi.com/pduspy.html).

## How it works

**ProtoSMS** hooks into Android's **Phone Services** process (`com.android.phone`) through Xposed.
From within that process, it calls Android's private `sendRawPdu` method to send raw SMS protocol
data units (PDUs).

## License

Distributed under the Mozilla Public License 2.0 (MPL 2.0). See [LICENSE](/LICENSE) for more
information.