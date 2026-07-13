package codes.limingjing.aichatdemo.Common;

public class BaseContext {
    private static ThreadLocal<String> threadLocal = new ThreadLocal<>();

    public static void setCurrentUserName(String username) {
        threadLocal.set(username);
    }
    public static String getCurrentUserName() {
        return threadLocal.get();
    }

    public static void removeCurrentUserName() {
        threadLocal.remove();
    }

}
