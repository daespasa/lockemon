#include "nro.c"
#include <assert.h>
#include <stdio.h>

static struct console run(uint32_t *image) {
    struct console out = {0};
    execute((unsigned char *) image, 12288, &out);
    return out;
}

int main(void) {
    uint32_t image[3072] = {
        [0] = 0x14000020, [4] = 0x304f524e, [6] = 12288,
        [8] = 0, 4096, 4096, 4096, 8192, 4096,
        [32] = 0x1000fc00, 0x52800602, 0x52800063, 0x0b030042, 0x71000463,
        0x54ffffc1, 0x39000002, 0x52800021, 0xd40004e1, 0xd40000e1
    };
    struct console out = run(image);
    assert(out.status == HALT && out.used == 1 && out.text[0] == '6');
    image[39] = 0x52808001; // mov w1, #1024
    image[41] = 0x17fffff7; // b 0x80
    assert(run(image).status == OVERFLOW);
    image[32] = 0x10000000; // adr x0, . (write to code)
    assert(run(image).status == FAULT);
    image[32] = 0xd65f03c0; // ret to null
    assert(run(image).status == FAULT);
    image[32] = 0x14000000;
    assert(run(image).status == BUDGET);
    image[32] = 0xd4000421;
    assert(run(image).status == UNSUPPORTED);
    image[9] = UINT32_MAX;
    assert(run(image).status == INVALID);
    puts("NRO: 7 checks passed");
}
