// SPDX-License-Identifier: GPL-3.0-or-later
//! Bytes in, bounded data-only model out. No files, network, keys or saved state.
//! The canonical engine stays in GoreeCloud/goreemark; this crate only exposes it.
use goreemark::{
    sdk::{preview, PreviewInput},
    Document, Profile, MAX_SOURCE,
};

/// Only marked GoreeMark source is admitted; plain Markdown is not reinterpreted.
fn render(bytes: &[u8]) -> Option<Vec<u8>> {
    if Document::parse(bytes).ok()?.profile() != Profile::GoreeMark01 {
        return None;
    }
    preview(PreviewInput::Source(bytes)).ok()?.into_json().ok()
}

/// Returns null when the document is refused. Release a result with
/// `viewer_goreemark_free` and the same length.
///
/// # Safety
/// `input` must be readable for `len` bytes and `out_len` must be writable.
#[no_mangle]
pub unsafe extern "C" fn viewer_goreemark_preview(
    input: *const u8,
    len: usize,
    out_len: *mut usize,
) -> *mut u8 {
    if input.is_null() || out_len.is_null() || len > MAX_SOURCE {
        return std::ptr::null_mut();
    }
    match render(std::slice::from_raw_parts(input, len)) {
        Some(json) => {
            let json = json.into_boxed_slice();
            *out_len = json.len();
            Box::into_raw(json) as *mut u8
        }
        None => std::ptr::null_mut(),
    }
}

/// # Safety
/// `data` and `len` must come from one `viewer_goreemark_preview` call, once.
#[no_mangle]
pub unsafe extern "C" fn viewer_goreemark_free(data: *mut u8, len: usize) {
    if !data.is_null() {
        drop(Box::from_raw(std::ptr::slice_from_raw_parts_mut(data, len)));
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    fn call(bytes: &[u8]) -> Option<Vec<u8>> {
        let mut len = 0;
        unsafe {
            let data = viewer_goreemark_preview(bytes.as_ptr(), bytes.len(), &mut len);
            if data.is_null() {
                return None;
            }
            let copy = std::slice::from_raw_parts(data, len).to_vec();
            viewer_goreemark_free(data, len);
            Some(copy)
        }
    }
    #[test]
    fn exact_model_and_refusals() {
        let source = b"<!-- goreemark:0.1 -->\n# Title\n";
        let expected = preview(PreviewInput::Source(source)).unwrap();
        assert_eq!(call(source).unwrap(), expected.into_json().unwrap());
        for bad in [
            &b""[..],
            b"# Markdown",
            b"<!-- goreemark:9.9 -->\n",
            b"<!-- goreemark:0.1 -->\n\xff",
            b"<!-- goreemark:0.1 -->\n```gmd:unknown\nx\n```\n",
        ] {
            assert!(call(bad).is_none());
        }
        assert!(call(&vec![b' '; MAX_SOURCE + 1]).is_none());
        let mut len = 0;
        assert!(unsafe { viewer_goreemark_preview(std::ptr::null(), 0, &mut len) }.is_null());
        unsafe { viewer_goreemark_free(std::ptr::null_mut(), 0) };
    }
}
