package codes.limingjing.aichatdemo.service;


import codes.limingjing.aichatdemo.pojo.User;
import codes.limingjing.aichatdemo.vo.UserVo;
import org.springframework.stereotype.Service;

@Service
public interface UserService {
    public UserVo login(User user);

    public String register(User user);
}
