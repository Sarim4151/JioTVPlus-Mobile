use std::ffi::c_void;

// Minimal JNI smoke-test symbol. Keep platform services (Media3, DRM, codecs,
// networking and lifecycle) in Android/Kotlin; move work to Rust only after profiling.
#[no_mangle]
pub extern "system" fn Java_com_sarim_jiotvplus_mobile_nativebridge_RustBridge_nativeAdd(
    _env: *mut c_void,
    _class: *mut c_void,
    a: i32,
    b: i32,
) -> i32 {
    a.saturating_add(b)
}
