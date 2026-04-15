package com.xiaozhi.controller.admin;

import com.xiaozhi.result.Result;
import com.xiaozhi.service.ImageUploadService;
import java.io.IOException;
import javax.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/admin/common")
public class CommonController {

    private final ImageUploadService images;

    public CommonController(ImageUploadService images) {
        this.images = images;
    }

    @PostMapping("/upload")
    public Result<String> upload(@RequestParam MultipartFile file, HttpServletRequest request)
        throws IOException {
        return images.upload(file, request);
    }
}
