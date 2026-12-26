use std::ffi::c_void;

/// JNI bridge used by the Kotlin drawing UI.
/// Keeps brush-size validation in the native Rust core.
#[no_mangle]
pub extern "system" fn Java_com_zyvora_zair_MainActivity_nativeNormalizeBrushSize(
    _env: *mut c_void,
    _activity: *mut c_void,
    value: f32,
) -> f32 {
    if value.is_finite() {
        value.clamp(1.0, 64.0)
    } else {
        5.0
    }
}

/// Exponential smoothing for camera-tracked drawing coordinates.
#[no_mangle]
pub extern "system" fn Java_com_zyvora_zair_MainActivity_nativeSmoothCoordinate(
    _env: *mut c_void,
    _activity: *mut c_void,
    previous: f32,
    current: f32,
    alpha: f32,
) -> f32 {
    if !previous.is_finite() || !current.is_finite() {
        return current;
    }
    let factor = if alpha.is_finite() { alpha.clamp(0.0, 1.0) } else { 0.42 };
    previous + (current - previous) * factor
}
