package codes.limingjing.aichatdemo.Service;

import codes.limingjing.aichatdemo.Pojo.SessionDocument;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface SessionDocumentService {

    /**
     * 上传并在会话中处理附件
     * @param sessionId 会话ID
     * @param userName  用户名
     * @param file      上传的文件
     * @return          处理后的 SessionDocument
     */
    SessionDocument processAndSave(String sessionId, String userName, MultipartFile file) throws Exception;

    /**
     * 根据 SessionId 获取当前会话所有的文档
     */
    List<SessionDocument> getDocumentsBySessionId(String sessionId, String userName);
}
