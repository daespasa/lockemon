// Independent driver check. This does not translate Switch GPU commands.
#include <jni.h>
#include <vulkan/vulkan.h>

static int check_queue(VkPhysicalDevice gpu, uint32_t family) {
    float priority = 1.0f;
    VkDeviceQueueCreateInfo queueInfo = {
        .sType = VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO,
        .queueFamilyIndex = family, .queueCount = 1, .pQueuePriorities = &priority
    };
    VkDeviceCreateInfo deviceInfo = {
        .sType = VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO,
        .queueCreateInfoCount = 1, .pQueueCreateInfos = &queueInfo
    };
    VkDevice device;
    if (vkCreateDevice(gpu, &deviceInfo, NULL, &device) != VK_SUCCESS) return 0;
    VkQueue queue;
    vkGetDeviceQueue(device, family, 0, &queue);
    VkFence fence;
    VkFenceCreateInfo info = { .sType = VK_STRUCTURE_TYPE_FENCE_CREATE_INFO };
    int ready = 0;
    if (vkCreateFence(device, &info, NULL, &fence) == VK_SUCCESS) {
        // Submit a synchronization point on the graphics queue.
        if (vkQueueSubmit(queue, 0, NULL, fence) == VK_SUCCESS) {
            VkResult result = vkWaitForFences(device, 1, &fence, VK_TRUE, 1000000000ULL);
            ready = result == VK_SUCCESS;
            // Do not destroy a fence still in use by the GPU.
            if (!ready) vkDeviceWaitIdle(device);
        }
        vkDestroyFence(device, fence, NULL);
    }
    vkDestroyDevice(device, NULL);
    return ready;
}

JNIEXPORT jint JNICALL Java_dev_lockemon_game_SwitchGraphics_probeVulkan(JNIEnv *env, jobject self) {
    VkInstanceCreateInfo info = { .sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO };
    VkInstance instance;
    if (vkCreateInstance(&info, NULL, &instance) != VK_SUCCESS) return 0;
    uint32_t version = 0, count = 8;
    VkPhysicalDevice devices[8];
    VkResult result = vkEnumeratePhysicalDevices(instance, &count, devices);
    if (result == VK_SUCCESS || result == VK_INCOMPLETE) {
        for (uint32_t i = 0; i < count && !version; i++) {
            VkQueueFamilyProperties families[32];
            uint32_t n = 32;
            vkGetPhysicalDeviceQueueFamilyProperties(devices[i], &n, families);
            for (uint32_t j = 0; j < n; j++) {
                if ((families[j].queueFlags & VK_QUEUE_GRAPHICS_BIT) && check_queue(devices[i], j)) {
                    VkPhysicalDeviceProperties props;
                    vkGetPhysicalDeviceProperties(devices[i], &props);
                    version = props.apiVersion;
                    break;
                }
            }
        }
    }
    vkDestroyInstance(instance, NULL);
    return version;
}
