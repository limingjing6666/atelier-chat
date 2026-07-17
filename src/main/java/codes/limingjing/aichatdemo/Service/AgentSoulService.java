package codes.limingjing.aichatdemo.Service;

import codes.limingjing.aichatdemo.Pojo.AgentSoul;

import java.util.List;

/**
 * Agent Soul(智能体人设)管理服务。
 */
public interface AgentSoulService {

    AgentSoul create(String username, String name, String content);

    List<AgentSoul> listByUser(String username);

    AgentSoul getById(String id);

    void update(String id, String name, String content);

    boolean delete(String id);
}
