# সখা (Sokha)

**সখা** — একটি সম্পূর্ণ ফ্রি, হ্যান্ডস-ফ্রি ভয়েস সহায়ক অ্যান্ড্রয়েড অ্যাপ।

[![Latest APK](https://img.shields.io/badge/APK-download-7DD3A8)](https://github.com/mdirfanahmedrabbe-design/sokha/releases/latest/download/app-debug.apk)

## সরাসরি ডাউনলোড

https://github.com/mdirfanahmedrabbe-design/sokha/releases/latest/download/app-debug.apk

## স্টেজ ৫: ভিডিও এডিটর, ম্যাক্রো রেকর্ডার ও কল সহায়ক

- **হালকা ভিডিও এডিটর:** Android-এর নিজস্ব MediaExtractor, MediaCodec ও MediaMuxer ব্যবহার করে: ট্রিম, মিউট, অডিও এক্সট্রাক্ট (.m4a), ০.৫x/২x স্পিড, রোটেট, Movies/Sokha-এ এক্সপোর্ট। ভয়েসওভার মাক্সিং স্লাইডারসহ।
- **ম্যাক্রো রেকর্ডার:** "শেখাও" দিয়ে accessibility-তে সর্বোচ্চ ২ মিনিট ট্যাপ রেকর্ড, নাম দিয়ে সেভ, ভয়েসে রিপ্লে। সেনসিটিভ অ্যাকশনে হ্যাঁ/না গেট।
- **কল সহায়ক:** "মাকে ফোন করো" ডায়াল, "স্পিকার অন/বন্ধ", কল নোট সেভ, কল শেষে "কল শেষ। নোট রাখব? মনে করিয়ে দেব?" কার্ড।
- ⚠️ Android কলের ভিতরে কথা বলতে/রেকর্ড করতে দেয় না — সখা স্পষ্ট বলে।

বিস্তারিত কোড: app/src/main/java/com/irfan/sokha/

MIT License
## স্টেজ ৬: নিজে ভিডিও এডিট (হাতে না শিখিয়ে)

- সখা নিজেই ভিডিও এডিট করে; CapCut/InShot/VN/Gallery ম্যাক্রো টেমপ্লেট আর নেই।
- চ্যাট/ভয়েস: "ভিডিও এডিট করো" বা "শুরুটা কেটে দাও, ব্যাকগ্রাউন্ড মিউজিক দাও, সাবটাইটেল বসাও" — একবার ভিডিও চায়, প্ল্যান বানায়, নিজে চালায়, নতুন ফাইল Movies/Sokha-তে সেভ করে (মূল অপরিবর্তিত), আগে/পরে কার্ড ও আনডু/শেয়ার অফার করে। অস্পষ্ট হলে একটি ছোট প্রশ্ন; না হলে যুক্তিসঙ্গত ডিফল্ট বাছে।
- ক্ষমতা: ট্রিম, মাঝখান কেটে জোড়া, একাধিক ক্লিপ জোড়া, মিউট/অডিও বদল, ব্যাকগ্রাউন্ড মিউজিক, স্পিড, রোটেট/ক্রপ (9:16/1:1/16:9), সাবটাইটেল, TTS ভয়েসওভার, অডিও বের, WhatsApp-এর জন্য কম্প্রেস, ফেড। Android-এর নিজস্ব MediaExtractor/MediaCodec/MediaMuxer, minSdk 26, কোনো পেইড API নেই।
- প্রাকৃতিক বাংলা এডিট বাক্য গ্রহণ করে, বিল্ট-ইন এডিটরে রুট করে, ফলাফল চ্যাট কার্ড হিসেবে আসে।
- এডিট প্ল্যানার ও নতুন পার্সারের ইউনিট টেস্ট যোগ করা হয়েছে।

## Stage 7: Universal AI Agent features

- Skill library, task journal, audit log, decisions, automation, custom tools, dashboard commands.
- Memory upgrades: topic/project/tag/source/confidence/version/history/archive/export/restore/dedupe/sensitive guard.
- Honest limits for impossible-on-phone tasks.
- Self-evaluation worker via WorkManager.
