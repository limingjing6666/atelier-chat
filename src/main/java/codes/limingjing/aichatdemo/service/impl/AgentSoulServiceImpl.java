package codes.limingjing.aichatdemo.service.impl;

import codes.limingjing.aichatdemo.pojo.AgentSoul;
import codes.limingjing.aichatdemo.service.AgentSoulService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

@Service
public class AgentSoulServiceImpl implements AgentSoulService {

    private static final String COLLECTION = "agent_souls";

    @Autowired
    private MongoTemplate mongoTemplate;

    @Override
    public AgentSoul create(String username, String name, String content) {
        AgentSoul soul = new AgentSoul();
        soul.setUserName(username);
        soul.setName(name);
        soul.setContent(content);
        soul.setCreateTime(new Date());
        soul.setUpdateTime(new Date());

        return mongoTemplate.insert(soul, COLLECTION);
    }

    @Override
    public List<AgentSoul> listByUser(String username) {
        Query query = Query.query(Criteria.where("userName").is(username));
        return mongoTemplate.find(query, AgentSoul.class, COLLECTION);
    }

    @Override
    public AgentSoul getById(String id) {
        Query query = Query.query(Criteria.where("_id").is(id));
        return mongoTemplate.findOne(query, AgentSoul.class, COLLECTION);
    }

    @Override
    public void update(String id, String name, String content) {
        Query query = Query.query(Criteria.where("_id").is(id));
        Update update = new Update();
        if (name != null) update.set("name", name);
        if (content != null) update.set("content", content);
        update.set("updateTime", new Date());

        mongoTemplate.updateFirst(query, update, AgentSoul.class, COLLECTION);
    }

    @Override
    public boolean delete(String id) {
        Query query = Query.query(Criteria.where("_id").is(id));
        return mongoTemplate.remove(query, AgentSoul.class, COLLECTION).getDeletedCount() > 0;
    }
}
