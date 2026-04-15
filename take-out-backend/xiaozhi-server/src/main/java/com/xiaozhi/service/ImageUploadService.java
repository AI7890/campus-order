package com.xiaozhi.service;

import com.xiaozhi.exception.BaseException;
import com.xiaozhi.result.Result;
import java.io.*;
import java.nio.file.*;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@org.springframework.stereotype.Service
public class ImageUploadService {

    @org.springframework.beans.factory.annotation.Autowired
    private com.xiaozhi.utils.AliOssUtil oss;

    @Value("${xiaozhi.upload-storage:oss}")
    private String storage;

    @Value("${xiaozhi.upload-dir:${user.dir}/uploads}")
    private String directory;

    public Result<String> upload(MultipartFile file, HttpServletRequest request)
        throws IOException {
        if (file.isEmpty() || file.getSize() > 5 * 1024 * 1024) throw new BaseException(
            "请选择5MB以内的图片"
        );
        byte[] bytes = file.getBytes();
        // Re-encode accepted raster input to PNG; neither original filenames nor executable content are served.
        java.awt.image.BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
        if (
            image == null || image.getWidth() > 6000 || image.getHeight() > 6000
        ) throw new BaseException("请选择尺寸不超过6000像素的PNG或JPEG图片");
        String name = UUID.randomUUID() + ".png";
        if ("oss".equalsIgnoreCase(storage)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ImageIO.write(image, "png", output);
            try {
                return Result.success(oss.upload(output.toByteArray(), "images/" + name));
            } catch (Exception ex) {
                throw new BaseException("图片上传云存储失败，请检查OSS配置或权限");
            }
        }
        Path dir = Paths.get(directory).toAbsolutePath();
        Files.createDirectories(dir);
        ImageIO.write(image, "png", dir.resolve(name).toFile());
        String origin =
            request.getScheme() +
            "://" +
            request.getServerName() +
            (request.getServerPort() == 80 || request.getServerPort() == 443
                ? ""
                : ":" + request.getServerPort());
        return Result.success(origin + "/media/" + name);
    }
}
