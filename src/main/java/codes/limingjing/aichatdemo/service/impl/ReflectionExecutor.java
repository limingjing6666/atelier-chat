package codes.limingjing.aichatdemo.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executor;

/**
 * 反思任务异步执行器(问题 1 修复)。
 *
 * 为什么需要这个独立 Bean:
 *   Spring 的 @Async 是基于 AOP 代理实现的。如果在同一个类内部
 *   方法 A 直接调用方法 B(即使 B 标了 @Async),走的是原始对象
 *   而不是代理对象,@Async 注解完全不生效,会变成同步阻塞调用。
 *
 *   MemoryReflectionService.tick() 想异步触发 doReflection(),
 *   如果 doReflection() 标 @Async 并被 this 调用,会同步执行,
 *   把主对话的 SSE 响应拖长 10-30 秒。
 *
 * 解决方案:
 *   把异步调度拆到独立 Bean,通过 Spring 注入的代理对象调用,
 *   @Async 才能正确生效。
 *
 * 线程池:
 *   使用独立的 memoryReflectionExecutor(问题 5 修复),
 *   与文档处理线程池隔离。
 */
@Slf4j
@Component
public class ReflectionExecutor {

    private final Executor memoryReflectionExecutor;

    @Autowired
    public ReflectionExecutor(@Qualifier("memoryReflectionExecutor") Executor memoryReflectionExecutor) {
        this.memoryReflectionExecutor = memoryReflectionExecutor;
    }

    /**
     * 在反思专用线程池中异步执行反思任务。
     *
     * @param sessionId 会话 ID
     * @param task      反思任务(方法引用,通常指向 MemoryReflectionService.doReflection)
     */
    public void runReflection(String sessionId, java.util.function.Consumer<String> task) {
        memoryReflectionExecutor.execute(() -> {
            try {
                task.accept(sessionId);
            } catch (Exception e) {
                // 兜底:即使 task 内部没 catch,也不能让异常逃逸到线程池
                log.warn("反思任务异常逃逸 (session={}): {}", sessionId, e.getMessage(), e);
            }
        });
    }
}
