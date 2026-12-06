// SPDX-License-Identifier: GPL-3.0-or-later
//! Bounded, read-only UTF-8 preview contract. No I/O or network.
pub const MAX_BYTES: usize = 2 * 1024 * 1024;
#[repr(i32)]
#[derive(Debug, PartialEq, Eq)]
pub enum PreviewStatus {
    Ready = 0,
    TooLarge = 1,
    Unsupported = 2,
    InvalidUtf8 = 3,
    InvalidInput = 4,
}

pub fn validate(bytes: &[u8]) -> PreviewStatus {
    if bytes.len() > MAX_BYTES {
        return PreviewStatus::TooLarge;
    }
    if bytes.starts_with(b"%PDF-")
        || bytes
            .iter()
            .any(|&b| b < 0x20 && !matches!(b, b'\n' | b'\r' | b'\t'))
    {
        return PreviewStatus::Unsupported;
    }
    if std::str::from_utf8(bytes).is_err() {
        return PreviewStatus::InvalidUtf8;
    }
    PreviewStatus::Ready
}

/// C callers must provide a readable allocation of at least len bytes when len > 0.
/// No pointer is retained. No ownership transfer. Oversized buffers are rejected before dereference.
/// # Safety
/// Non-null, non-empty input must be valid for immutable reads of len bytes.
#[no_mangle]
pub unsafe extern "C" fn viewer_validate_utf8(data: *const u8, len: usize) -> i32 {
    if len > MAX_BYTES {
        return PreviewStatus::TooLarge as i32;
    }
    if len == 0 {
        return PreviewStatus::Ready as i32;
    }
    if data.is_null() {
        return PreviewStatus::InvalidInput as i32;
    }
    validate(unsafe { std::slice::from_raw_parts(data, len) }) as i32
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn valid_unicode_and_empty() {
        for b in ["", "a\t\r\n", "日本語 — café"].map(str::as_bytes) {
            assert_eq!(validate(b), PreviewStatus::Ready);
        }
    }
    #[test]
    fn refuses_binary_and_pdf() {
        for b in [
            b"a\0b".as_slice(),
            b"%PDF-1.7".as_slice(),
            b"a\x1bb".as_slice(),
        ] {
            assert_eq!(validate(b), PreviewStatus::Unsupported);
        }
    }
    #[test]
    fn strict_utf8() {
        assert_eq!(validate(&[0xc0, 0xaf]), PreviewStatus::InvalidUtf8);
    }
    #[test]
    fn bounds_and_ffi() {
        let b = vec![b'a'; MAX_BYTES];
        assert_eq!(validate(&b), PreviewStatus::Ready);
        assert_eq!(
            validate(&vec![b'a'; MAX_BYTES + 1]),
            PreviewStatus::TooLarge
        );
        unsafe {
            assert_eq!(viewer_validate_utf8(std::ptr::null(), 0), 0);
            assert_eq!(viewer_validate_utf8(std::ptr::null(), 1), 4);
            assert_eq!(viewer_validate_utf8(std::ptr::null(), MAX_BYTES + 1), 1);
            assert_eq!(viewer_validate_utf8(b.as_ptr(), b.len()), 0);
        }
    }
}
