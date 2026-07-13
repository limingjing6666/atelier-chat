package codes.limingjing.aichatdemo.Controller;

import codes.limingjing.aichatdemo.Pojo.User;
import codes.limingjing.aichatdemo.Service.UserService;
import codes.limingjing.aichatdemo.Vo.UserVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/api/user")
public class AuthController {

    @Autowired
    private UserService userService;


    @PostMapping("/login")
    public UserVo login(@RequestBody User user) {
        return userService.Login(user);
    }


    @PostMapping("/register")
    public String  register(@RequestBody User user) {
        return userService.register(user);
    }

}
