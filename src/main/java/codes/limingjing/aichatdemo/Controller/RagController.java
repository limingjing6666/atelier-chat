package codes.limingjing.aichatdemo.Controller;


import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/v1/api/rag")
public class RagController {
    @PostMapping("/upload")
    public String uploadKB(@RequestParam("file") MultipartFile file) {
        return "Not implemented";
    }
}
