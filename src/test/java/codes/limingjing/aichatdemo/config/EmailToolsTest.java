package codes.limingjing.aichatdemo.config;

import codes.limingjing.aichatdemo.functioncall.EmailTools;
import codes.limingjing.aichatdemo.functioncall.ToolSessionResolver;
import codes.limingjing.aichatdemo.service.EmailConnectionService;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

class EmailToolsTest {

    @Test
    void sendsUsingTheOwnerOfTheChatSession() throws Exception {
        var resolver = mock(ToolSessionResolver.class);
        var mail = mock(EmailConnectionService.class);
        when(resolver.resolveUserName("chat-1")).thenReturn("alice");

        new EmailTools(resolver, mail).sendEmail("chat-1", "bob@example.com", "Hello", "Hi");

        verify(mail).send("alice", "bob@example.com", "Hello", "Hi");
    }
}
