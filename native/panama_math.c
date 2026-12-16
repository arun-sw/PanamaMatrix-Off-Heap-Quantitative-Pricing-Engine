#include <stdint.h>
#ifdef _WIN32
#define API __declspec(dllexport)
#else
#define API __attribute__((visibility("default")))
#endif

API double panama_add(double a, double b) {
    return a + b;
}

API float panama_dot_f32(const float *a, const float *b, int32_t length) {
    float result = 0.0f;
    for (int32_t i = 0; i < length; i++) {
        result += a[i] * b[i];
    }
    return result;
}

API void panama_scale_f32(const float *input, float *output, int32_t length, float factor) {
    for (int32_t i = 0; i < length; i++) {
        output[i] = input[i] * factor;
    }
}
