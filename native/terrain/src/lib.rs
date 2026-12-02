use std::slice;

const SECTION: usize = 4096;
const MAX_SECTIONS: usize = 24;

fn pack(choices: &[u8], domain: usize, palettes: &mut [u8], words: &mut [u64]) -> bool {
    let height = choices.len() / 256;
    let sections = height / 16;
    let max_bits = (usize::BITS - (domain - 1).leading_zeros()).max(4) as usize;
    let stride = SECTION.div_ceil(64 / max_bits);
    if palettes.len() != sections * (1 + domain) || words.len() != sections * stride {
        return false;
    }
    let mut indices = [0u8; SECTION];
    for section in 0..sections {
        let palette = &mut palettes[section * (domain + 1)..(section + 1) * (domain + 1)];
        let mut lookup = [u8::MAX; 256];
        let mut count = 0usize;
        for (y, row) in indices.chunks_exact_mut(256).enumerate() {
            for (column, index) in row.iter_mut().enumerate() {
                let code = choices[column * height + section * 16 + y] as usize;
                let mut slot = lookup[code];
                if slot == u8::MAX {
                    if code >= domain {
                        return false;
                    }
                    slot = count as u8;
                    count += 1;
                    palette[count] = code as u8;
                    lookup[code] = slot;
                }
                *index = slot;
            }
        }
        palette[0] = count as u8;
        if count == 1 {
            continue;
        }
        let bits = (usize::BITS - (count - 1).leading_zeros()).max(4) as usize;
        let output = &mut words[section * stride..(section + 1) * stride];
        for (word, group) in output.iter_mut().zip(indices.chunks(64 / bits)) {
            *word = group.iter().rev().fold(0, |value, &index| (value << bits) | u64::from(index));
        }
    }
    true
}

/// Packs one validated Java terrain volume. Returns zero on success.
///
/// # Safety
/// The caller supplies three disjoint buffers live for the call, of the stated
/// lengths. The output word buffer must be aligned for u64. No pointer is retained.
#[no_mangle]
pub unsafe extern "C" fn wga_pack_terrain_v1(
    input: *const u8, blocks: i32, domain: i32,
    palettes: *mut u8, palette_bytes: i32, words: *mut u64, word_count: i32,
) -> i32 {
    if blocks <= 0 || blocks as usize > SECTION * MAX_SECTIONS || blocks as usize % SECTION != 0
        || !(1..=255).contains(&domain) || palette_bytes <= 0 || word_count <= 0
        || input.is_null() || palettes.is_null() || words.is_null() {
        return -1;
    }
    let sections = blocks as usize / SECTION;
    let max_bits = (i32::BITS - (domain - 1).leading_zeros()).max(4) as usize;
    if palette_bytes as usize != sections * (domain as usize + 1)
        || word_count as usize != sections * SECTION.div_ceil(64 / max_bits) {
        return -1;
    }
    let input = unsafe { slice::from_raw_parts(input, blocks as usize) };
    let palettes = unsafe { slice::from_raw_parts_mut(palettes, palette_bytes as usize) };
    let words = unsafe { slice::from_raw_parts_mut(words, word_count as usize) };
    if pack(input, domain as usize, palettes, words) { 0 } else { -1 }
}
