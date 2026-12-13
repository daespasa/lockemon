// Standalone NRO with two Horizon calls and no runtime or assets.
// clang --target=aarch64-none-elf -c sample.S -o sample.o
// llvm-objcopy -O binary --only-section=.text sample.o sample.nro
.text
    b start
.org 0x10
    .ascii "NRO0"
    .word 0, 0x3000, 0
    .word 0, 0x1000, 0x1000, 0x1000, 0x2000, 0x1000
.org 0x80
start:
    adr x0, message
    mov x1, #(end - message)
    svc #0x27
    svc #0x07
.org 0x1000
message:
    .ascii "Hola desde ARM64"
end:
.org 0x3000
