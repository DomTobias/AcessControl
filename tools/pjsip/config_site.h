/* Configuração mínima do PJSIP para o Access Control (Android).
 * Só o que o app usa: SIP (UDP/TCP), G.711, telephone-event, H.264 via MediaCodec (HW). */
#define PJ_CONFIG_ANDROID 1
#define PJMEDIA_HAS_VIDEO 1
#define PJMEDIA_HAS_ANDROID_MEDIACODEC 1
#define PJMEDIA_HAS_OPENH264_CODEC 0
#define PJMEDIA_HAS_FFMPEG 0
#define PJMEDIA_HAS_SRTP 0
#define PJMEDIA_HAS_G722_CODEC 0
#define PJMEDIA_HAS_G7221_CODEC 0
#define PJMEDIA_HAS_GSM_CODEC 0
#define PJMEDIA_HAS_ILBC_CODEC 0
#define PJMEDIA_HAS_SPEEX_CODEC 0
#define PJMEDIA_HAS_L16_CODEC 0
#define PJMEDIA_HAS_OPUS_CODEC 0
#define PJMEDIA_HAS_SILK_CODEC 0
#define PJMEDIA_HAS_BCG729 0
#define PJMEDIA_HAS_PASSTHROUGH_CODECS 0
#define PJSUA_MAX_CALLS 4
#define PJ_LOG_MAX_LEVEL 5
#include <pj/config_site_sample.h>
