#include <jni.h>
#include <stddef.h>
extern void paw_scene(const float*,float*,size_t,float,float,float);
JNIEXPORT void JNICALL Java_com_cinnamley_pawisland_WallScene_frame(
 JNIEnv *env,jclass cls,jobject input,jobject output,jint n,jfloat t,jfloat d,jfloat bass){
    if(n<1 || n>4096 || (*env)->GetDirectBufferCapacity(env,input)<32*n ||
       (*env)->GetDirectBufferCapacity(env,output)<32*n)return;
    const float *src=(*env)->GetDirectBufferAddress(env,input);
    float *dst=(*env)->GetDirectBufferAddress(env,output);
    if(src && dst && src!=dst)paw_scene(src,dst,n,t,d,bass);
}
