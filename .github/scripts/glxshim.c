/* The test machine's X server (Xvfb + Mesa software GL) has no sRGB-capable or
 * multisampled GLX configs, so the game's OpenGL window can't be made there and
 * the game quietly falls back to Vulkan. His PC runs OpenGL, so the tests must too.
 * This library stands in for libGL (found as libGL.so.1 first): it leaves the sRGB and
 * multisample wishes out of the config request and forwards everything else to
 * the real libGL (it links to it, so every other glX function is found through it).
 * Build: gcc -shared -fPIC -O2 -o libglxshim.so glxshim.c -Wl,--no-as-needed /usr/lib/x86_64-linux-gnu/libGL.so.1 -ldl */
#define _GNU_SOURCE
#include <dlfcn.h>
#include <string.h>
#include <stdio.h>

typedef struct _XDisplay Display;
typedef void *GLXFBConfig;
typedef void XVisualInfo;

#define SRGB 0x20B2
#define SAMPLE_BUFFERS 100000
#define SAMPLES 100001

#ifndef REAL_GL
#define REAL_GL "libGL.so.1"
#endif

static void *gl(const char *name) {
    static void *lib;
    if (!lib) lib = dlopen(REAL_GL, RTLD_NOW | RTLD_GLOBAL);
    return lib ? dlsym(lib, name) : 0;
}

__attribute__((constructor)) static void loaded(void) { fprintf(stderr, "[glxshim] loaded in place of libGL\n"); }

static void show(const char *what, const int *in) {
    static int shown;
    if (shown++ >= 4) return;
    fprintf(stderr, "[glxshim] %s asks:", what);
    for (int i = 0; in && in[i] != 0 && i < 80; i++) fprintf(stderr, " 0x%x", in[i]);
    fprintf(stderr, "\n");
}

static int dropped(int a) { return a == SRGB || a == SAMPLE_BUFFERS || a == SAMPLES; }

static void note(const char *what, int a, int v) {
    static int said;
    if (said++ < 8) fprintf(stderr, "[glxshim] %s: left out 0x%x=%d\n", what, a, v);
}

XVisualInfo *glXChooseVisual(Display *d, int screen, int *in) {
    static XVisualInfo *(*real)(Display *, int, int *);
    if (!real) real = gl("glXChooseVisual");
    show("glXChooseVisual", in);
    int out[256], n = 0;
    for (int i = 0; in && in[i] != 0 && n < 250; ) {
        int a = in[i];
        if (a == 1 || a == 4 || a == 5 || a == 6) { out[n++] = a; i++; continue; } /* GLX_USE_GL, RGBA, DOUBLEBUFFER, STEREO: no value here */
        if (dropped(a)) { note("glXChooseVisual", a, in[i + 1]); i += 2; continue; }
        out[n++] = a; out[n++] = in[i + 1]; i += 2;
    }
    out[n] = 0;
    return real(d, screen, out);
}

GLXFBConfig *glXChooseFBConfig(Display *d, int screen, const int *in, int *count) {
    static GLXFBConfig *(*real)(Display *, int, const int *, int *);
    if (!real) real = gl("glXChooseFBConfig");
    show("glXChooseFBConfig", in);
    int out[256], n = 0;
    for (int i = 0; in && in[i] != 0 && n < 250; i += 2) {
        if (dropped(in[i])) { note("glXChooseFBConfig", in[i], in[i + 1]); continue; }
        out[n++] = in[i]; out[n++] = in[i + 1];
    }
    out[n] = 0;
    return real(d, screen, out, count);
}

typedef void (*fn)(void);

static fn ours(const char *name) {
    if (!strcmp(name, "glXChooseVisual")) return (fn)glXChooseVisual;
    if (!strcmp(name, "glXChooseFBConfig")) return (fn)glXChooseFBConfig;
    return 0;
}

fn glXGetProcAddressARB(const unsigned char *name) {
    static fn (*real)(const unsigned char *);
    if (!real) real = gl("glXGetProcAddressARB");
    fn f = ours((const char *)name);
    return f ? f : real(name);
}

fn glXGetProcAddress(const unsigned char *name) { return glXGetProcAddressARB(name); }
