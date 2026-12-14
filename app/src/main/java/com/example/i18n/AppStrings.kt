package com.example.i18n

import com.example.render.FacialAnimationType

enum class StudioLanguage(val code: String, val label: String) {
    ENGLISH("en", "EN"),
    BENGALI("bn", "বাংলা")
}

data class StudioStrings(
    val appTitle: String,
    val uploadPhoto: String,
    val changePhoto: String,
    val sampleWoman: String,
    val sampleMan: String,
    val notLiveCameraBadge: String,
    val statusDetecting: String,
    val noPortraitLoadedTitle: String,
    val noPortraitLoadedBody: String,
    val animationsHeading: String,
    val animSmile: String,
    val animPuff: String,
    val animDistrust: String,
    val animBlink: String,
    val animYawning: String,
    val animChewing: String,
    val animKiss: String,
    val animFear: String,
    val animMouthLeftRight: String,
    val consentTitle: String,
    val consentBody1: String,
    val consentBody2: String,
    val consentBody3: String,
    val consentCheckboxText: String,
    val consentAccept: String,
    val consentDecline: String,
    val noFaceError: String,
    val loadError: String
) {
    fun animationLabel(type: FacialAnimationType): String = when (type) {
        FacialAnimationType.SMILE -> animSmile
        FacialAnimationType.PUFF -> animPuff
        FacialAnimationType.DISTRUST -> animDistrust
        FacialAnimationType.BLINK -> animBlink
        FacialAnimationType.YAWNING -> animYawning
        FacialAnimationType.CHEWING -> animChewing
        FacialAnimationType.KISS -> animKiss
        FacialAnimationType.FEAR -> animFear
        FacialAnimationType.MOUTH_LEFT_RIGHT -> animMouthLeftRight
    }
}

fun stringsFor(lang: StudioLanguage): StudioStrings = when (lang) {
    StudioLanguage.ENGLISH -> StudioStrings(
        appTitle = "Face Studio",
        uploadPhoto = "Upload Photo",
        changePhoto = "Change Photo",
        sampleWoman = "Portrait A",
        sampleMan = "Portrait B",
        notLiveCameraBadge = "Animated Photo • Not Live Camera",
        statusDetecting = "Preparing portrait...",
        noPortraitLoadedTitle = "Select a Portrait Photo",
        noPortraitLoadedBody = "Choose a JPG or PNG portrait photo, or pick a sample below.",
        animationsHeading = "Animations",
        animSmile = "Smile",
        animPuff = "Puff",
        animDistrust = "Distrust",
        animBlink = "Blink",
        animYawning = "Yawning",
        animChewing = "Chewing",
        animKiss = "Kiss",
        animFear = "Fear",
        animMouthLeftRight = "Mouth left right",
        consentTitle = "Photo Processing Consent",
        consentBody1 = "Before animating this portrait, please confirm you have permission from the person pictured.",
        consentBody2 = "• Facial alignment runs locally on your device to animate the photo.",
        consentBody3 = "• The result is a realistic photo animation preview — not a live camera feed or identity verification tool.",
        consentCheckboxText = "I confirm I have consent to animate this photo.",
        consentAccept = "Continue",
        consentDecline = "Cancel",
        noFaceError = "No clear face was detected. Please upload a front-facing JPG or PNG portrait.",
        loadError = "Could not load the selected image. Please choose a valid JPG or PNG file."
    )

    StudioLanguage.BENGALI -> StudioStrings(
        appTitle = "ফেস স্টুডিও",
        uploadPhoto = "ছবি আপলোড",
        changePhoto = "ছবি বদলান",
        sampleWoman = "নমুনা ছবি ক",
        sampleMan = "নমুনা ছবি খ",
        notLiveCameraBadge = "অ্যানিমেটেড ছবি • লাইভ ক্যামেরা নয়",
        statusDetecting = "ছবি প্রস্তুত হচ্ছে...",
        noPortraitLoadedTitle = "একটি পোর্ট্রেট ছবি দিন",
        noPortraitLoadedBody = "আপনার ফোনের JPG বা PNG ছবি দিন, অথবা নিচের নমুনা ছবি বেছে নিন।",
        animationsHeading = "অ্যানিমেশন",
        animSmile = "Smile",
        animPuff = "Puff",
        animDistrust = "Distrust",
        animBlink = "Blink",
        animYawning = "Yawning",
        animChewing = "Chewing",
        animKiss = "Kiss",
        animFear = "Fear",
        animMouthLeftRight = "Mouth left right",
        consentTitle = "ছবি ব্যবহারের সম্মতি",
        consentBody1 = "ছবিটি অ্যানিমেট করার আগে অনুগ্রহ করে নিশ্চিত করুন যে ছবিতে থাকা ব্যক্তির অনুমতি আপনার আছে।",
        consentBody2 = "• মুখের অভিব্যক্তি তৈরির কাজটি সম্পূর্ণভাবে আপনার ডিভাইসে হয়।",
        consentBody3 = "• এটি একটি রিয়েলিস্টিক ফটো অ্যানিমেশন প্রিভিউ—লাইভ ক্যামেরা বা পরিচয় যাচাইকরণ টুল নয়।",
        consentCheckboxText = "আমি নিশ্চিত করছি যে এই ছবি ব্যবহারের অনুমতি আমার আছে।",
        consentAccept = "চালিয়ে যান",
        consentDecline = "বাতিল",
        noFaceError = "ছবিতে স্পষ্ট মুখ শনাক্ত হয়নি। অনুগ্রহ করে সামনে তাকানো JPG বা PNG ছবি দিন।",
        loadError = "ছবিটি লোড করা যায়নি। অনুগ্রহ করে সঠিক JPG বা PNG ফাইল বেছে নিন।"
    )
}
