/* SPDX-License-Identifier: GPL-3.0-or-later
   Android entry point for the Rust bridge. Copies bytes in and out, nothing else. */
#include <jni.h>
#include <stddef.h>
#include <stdint.h>
#include <stdlib.h>

#define MAX_SOURCE (256 * 1024)
#define MAX_MODEL (4 * 1024 * 1024)

uint8_t *viewer_goreemark_preview(const uint8_t *input, size_t len, size_t *out_len);
void viewer_goreemark_free(uint8_t *data, size_t len);

JNIEXPORT jbyteArray JNICALL
Java_com_goreecloud_viewer_GoreeMarkEngine_nativePreview(JNIEnv *env, jobject self, jbyteArray input) {
    (void)self;
    if (input == NULL) return NULL;
    jsize len = (*env)->GetArrayLength(env, input);
    if (len < 1 || len > MAX_SOURCE) return NULL;
    uint8_t *copy = malloc((size_t)len);
    if (copy == NULL) return NULL;
    (*env)->GetByteArrayRegion(env, input, 0, len, (jbyte *)copy);
    size_t size = 0;
    uint8_t *model = viewer_goreemark_preview(copy, (size_t)len, &size);
    free(copy);
    if (model == NULL) return NULL;
    jbyteArray result = NULL;
    if (size > 0 && size <= MAX_MODEL) {
        result = (*env)->NewByteArray(env, (jsize)size);
        if (result != NULL) (*env)->SetByteArrayRegion(env, result, 0, (jsize)size, (const jbyte *)model);
    }
    viewer_goreemark_free(model, size);
    return result;
}
