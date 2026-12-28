"""Compile and link Vərəq's GLES shaders on Linux with Mesa (no desktop needed)."""
import ctypes as ct
import os
import re
from pathlib import Path

os.environ.setdefault("EGL_PLATFORM", "surfaceless")
os.environ.setdefault("MESA_SHADER_CACHE_DISABLE", "true")
egl = ct.CDLL("libEGL.so.1")
ptr, integer = ct.c_void_p, ct.c_int
egl.eglGetProcAddress.restype = ptr
egl.eglGetProcAddress.argtypes = [ct.c_char_p]


def fn(name, result, *args):
    address = egl.eglGetProcAddress(name.encode())
    if not address:
        raise RuntimeError(name)
    return ct.CFUNCTYPE(result, *args)(address)


def check(obj, kind, status):
    ok = integer()
    fn("glGet" + kind + "iv", None, integer, integer, ptr)(obj, status, ct.byref(ok))
    if ok.value != 1:
        log = ct.create_string_buffer(4096)
        fn("glGet" + kind + "InfoLog", None, integer, integer, ptr, ptr)(obj, len(log), None, log)
        raise RuntimeError(log.value.decode())


def main():
    display = fn("eglGetDisplay", ptr, ptr)(None)
    if not fn("eglInitialize", integer, ptr, ptr, ptr)(display, None, None):
        raise RuntimeError("EGL initialization failed")
    attrs = (integer * 3)(0x3098, 2, 0x3038)
    context = fn("eglCreateContext", ptr, ptr, ptr, ptr, ptr)(display, None, None, attrs)
    if not context or not fn("eglMakeCurrent", integer, ptr, ptr, ptr, ptr)(display, None, None, context):
        raise RuntimeError("Mesa surfaceless EGL context required")
    path = Path(__file__).resolve().parents[1] / "app/src/main/java/az/velum/Curl.kt"
    program = fn("glCreateProgram", integer)()
    for name, stage in (("vertex", 0x8B31), ("fragment", 0x8B30)):
        source = re.search('private const val ' + name + '="""(.*?)"""', path.read_text(), re.S)
        shader = fn("glCreateShader", integer, integer)(stage)
        text = ct.c_char_p(source.group(1).encode())
        fn("glShaderSource", None, integer, integer, ptr, ptr)(shader, 1, ct.byref(text), None)
        fn("glCompileShader", None, integer)(shader)
        check(shader, "Shader", 0x8B81)
        fn("glAttachShader", None, integer, integer)(program, shader)
    fn("glLinkProgram", None, integer)(program)
    check(program, "Program", 0x8B82)
    print("PASS: Curl.kt GLES vertex + fragment shaders compiled and linked")


if __name__ == "__main__":
    main()
