/* SPDX-License-Identifier: GPL-3.0-or-later */
#pragma once
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
/* 0 ready, 1 too large, 2 unsupported, 3 invalid UTF-8, 4 invalid input.
 * Nonempty buffers must be valid for len bytes. Borrowed; never retained. */
int32_t viewer_validate_utf8(const uint8_t *data, size_t len);
#ifdef __cplusplus
}
#endif
