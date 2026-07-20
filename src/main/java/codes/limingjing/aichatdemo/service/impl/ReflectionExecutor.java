package codes.limingjing.aichatdemo.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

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
 *
 * 拒绝策略(P0 bug 修复):
 *   线程池用 AbortPolicy,队列满时抛 RejectedExecutionException。
 *   本方法显式捕获该异常,返回 false 通知调用方(MemoryReflectionService.tick)
 *   提交失败,让调用方回滚 inFlightReflections 标记,避免永久阻塞。
 *   之前的 DiscardPolicy 静默丢弃任务,导致 inFlightReflections 永不清除,
 *   该 session 的反思永久失效。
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
     * @return true 提交成功;false 提交失败(队列满,被 AbortPolicy 拒绝)
     *          调用方收到 false 时必须清理 inFlightReflections 标记,避免永久阻塞
     */
    public boolean runReflection(String sessionId, java.util.function.Consumer<String> task) {
        try {
            memoryReflectionExecutor.execute(() -> {
                try {
                    task.accept(sessionId);
                } catch (Exception e) {
                    // 兜底:即使 task 内部没 catch,也不能让异常逃逸到线程池
                    log.warn("反思任务异常逃逸 (session={}): {}", sessionId, e.getMessage(), e);
                }
            });
            return true;
        } catch (RejectedExecutionException e) {
            // 队列满,AbortPolicy 抛异常。调用方需清理 inFlightReflections 标记
            log.warn("反思任务提交失败 (session={}):线程池队列满,本次反思被丢弃", sessionId);
            return false;
        }
    }
}
