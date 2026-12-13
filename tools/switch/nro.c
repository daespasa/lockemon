// ARM64 console homebrew only. Never map guest bytes as native code.
#include <jni.h>
#include <unicorn/unicorn.h>
#include <string.h>

#define BASE 0x8000000ULL
#define STACK 0x10000000ULL
#define PAGE 4096
#define LIMIT (192 * 1024)

enum status { HALT, FAULT, UNSUPPORTED, OVERFLOW, BUDGET, INVALID };
struct console {
    unsigned char status;
    unsigned char text[1024];
    size_t used;
};

static void interrupt(uc_engine *cpu, uint32_t exception, void *user) {
    struct console *out = user;
    uint64_t pc, address, count, ok = 0;
    uint32_t opcode;
    out->status = FAULT;
    if (exception != 2 || uc_reg_read(cpu, UC_ARM64_REG_PC, &pc) ||
        uc_mem_read(cpu, pc - 4, &opcode, sizeof opcode)) goto stop;
    switch (opcode) {
        case 0xd40000e1: // svcExitProcess
            out->status = HALT;
            break;
        case 0xd40004e1: // svcOutputDebugString
            if (uc_reg_read(cpu, UC_ARM64_REG_X0, &address) ||
                uc_reg_read(cpu, UC_ARM64_REG_X1, &count)) break;
            if (count > sizeof out->text - out->used) {
                out->status = OVERFLOW;
                break;
            }
            if (count && uc_mem_read(cpu, address, out->text + out->used, count)) break;
            out->used += count;
            if (uc_reg_write(cpu, UC_ARM64_REG_X0, &ok)) break;
            out->status = BUDGET;
            return;
        default:
            out->status = UNSUPPORTED;
    }
stop:
    uc_emu_stop(cpu);
}

static void execute(const unsigned char *image, size_t size, struct console *out) {
    uint32_t header[16];
    out->status = INVALID;
    if (size < 128 || size > LIMIT) return;
    memcpy(header, image, sizeof header);
    if (memcmp(image + 16, "NRO0", 4) || header[6] != size || header[14] > LIMIT) return;
    size_t end = 0;
    for (int i = 8; i <= 12; i += 2) {
        if (header[i] != end || header[i+1] % PAGE || (!header[i+1] && i == 8)) return;
        end += header[i+1];
        if (end > size) return;
    }
    if (end != size) return;
    uc_engine *cpu;
    uc_hook hook;
    uint64_t sp = STACK + 16 * PAGE;
    out->status = FAULT;
    if (uc_open(UC_ARCH_ARM64, UC_MODE_ARM, &cpu)) return;
    for (int i = 8; i <= 12; i += 2) {
        size_t length = header[i+1];
        if (i == 12) length += (header[14] + PAGE - 1) & ~(PAGE - 1);
        uint32_t access = UC_PROT_READ | (i == 8 ? UC_PROT_EXEC : i == 12 ? UC_PROT_WRITE : 0);
        if (length && uc_mem_map(cpu, BASE + header[i], length, access)) goto done;
    }
    if (uc_mem_write(cpu, BASE, image, size) ||
        uc_mem_map(cpu, STACK, 16 * PAGE, UC_PROT_READ | UC_PROT_WRITE) ||
        uc_reg_write(cpu, UC_ARM64_REG_SP, &sp) ||
        uc_hook_add(cpu, &hook, UC_HOOK_INTR, interrupt, out, 1, 0)) goto done;
    out->status = BUDGET;
    if (uc_emu_start(cpu, BASE, UINT64_MAX, 250000, 100000) && out->status == BUDGET)
        out->status = FAULT;
done:
    uc_close(cpu);
}

JNIEXPORT jbyteArray JNICALL Java_dev_lockemon_game_SwitchService_runNro(
        JNIEnv *env, jobject self, jbyteArray bytes) {
    struct console out = { .status = INVALID };
    jsize size = (*env)->GetArrayLength(env, bytes);
    if (size > 0 && size <= LIMIT) {
        jbyte *data = (*env)->GetByteArrayElements(env, bytes, NULL);
        if (!data) return NULL;
        execute((unsigned char *) data, size, &out);
        (*env)->ReleaseByteArrayElements(env, bytes, data, JNI_ABORT);
    }
    jbyteArray result = (*env)->NewByteArray(env, 1 + out.used);
    if (result) (*env)->SetByteArrayRegion(env, result, 0, 1 + out.used, (jbyte *) &out);
    return result;
}
