package codes.limingjing.aichatdemo.Service;


import codes.limingjing.aichatdemo.Pojo.User;
import codes.limingjing.aichatdemo.Vo.UserVo;
import org.springframework.stereotype.Service;

@Service
public interface UserService {
    public UserVo login(User user);

    public String register(User user);
}
