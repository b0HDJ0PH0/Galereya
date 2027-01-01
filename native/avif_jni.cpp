#include <jni.h>
#include <android/bitmap.h>
#include <avif/avif.h>

extern "C" JNIEXPORT jobject JNICALL
Java_ru_hen_tai_ui_AvifNative_decodeNative(JNIEnv* env, jclass, jbyteArray dataArr, jint maxW) {
    if (!dataArr) return nullptr;
    jsize len = env->GetArrayLength(dataArr);
    if (len <= 0) return nullptr;
    jbyte* bytes = env->GetByteArrayElements(dataArr, nullptr);
    if (!bytes) return nullptr;

    avifDecoder* dec = avifDecoderCreate();
    dec->maxThreads = 4;
    dec->ignoreExif = AVIF_TRUE;
    dec->ignoreXMP = AVIF_TRUE;
    dec->strictFlags = AVIF_STRICT_DISABLED;

    jobject bmpObj = nullptr;
    if (avifDecoderSetIOMemory(dec, reinterpret_cast<const uint8_t*>(bytes), len) == AVIF_RESULT_OK &&
        avifDecoderParse(dec) == AVIF_RESULT_OK &&
        avifDecoderNextImage(dec) == AVIF_RESULT_OK) {

        avifImage* img = dec->image;
        if (maxW > 0 && (int)img->width > maxW * 1.4f) {
            uint32_t nw = (uint32_t)maxW;
            uint32_t nh = (uint32_t)((uint64_t)img->height * nw / img->width);
            if (nw > 0 && nh > 0) {
                avifDiagnostics diag;
                avifImageScale(img, nw, nh, &diag);
            }
        }

        jclass bmpCls = env->FindClass("android/graphics/Bitmap");
        jmethodID createBmp = env->GetStaticMethodID(bmpCls, "createBitmap", "(IILandroid/graphics/Bitmap$Config;)Landroid/graphics/Bitmap;");
        jclass cfgCls = env->FindClass("android/graphics/Bitmap$Config");
        jfieldID argbFld = env->GetStaticFieldID(cfgCls, "ARGB_8888", "Landroid/graphics/Bitmap$Config;");
        jobject cfg = env->GetStaticObjectField(cfgCls, argbFld);
        bmpObj = env->CallStaticObjectMethod(bmpCls, createBmp, (jint)img->width, (jint)img->height, cfg);

        void* pixels = nullptr;
        if (bmpObj && AndroidBitmap_lockPixels(env, bmpObj, &pixels) == ANDROID_BITMAP_RESULT_SUCCESS) {
            avifRGBImage rgb;
            avifRGBImageSetDefaults(&rgb, img);
            rgb.format = AVIF_RGB_FORMAT_RGBA;
            rgb.depth = 8;
            rgb.pixels = reinterpret_cast<uint8_t*>(pixels);
            rgb.rowBytes = img->width * 4;
            avifImageYUVToRGB(img, &rgb);
            AndroidBitmap_unlockPixels(env, bmpObj);
        }
    }
    avifDecoderDestroy(dec);
    env->ReleaseByteArrayElements(dataArr, bytes, JNI_ABORT);
    return bmpObj;
}
