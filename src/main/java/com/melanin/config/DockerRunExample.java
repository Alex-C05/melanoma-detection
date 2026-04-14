package com.melanin.config;

import com.spotify.docker.client.DefaultDockerClient;
import com.spotify.docker.client.DockerClient;

import com.spotify.docker.client.LogStream;
import com.spotify.docker.client.exceptions.DockerCertificateException;
import com.spotify.docker.client.exceptions.DockerException;
import com.spotify.docker.client.messages.*;
import com.spotify.docker.client.messages.mount.Mount;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class DockerRunExample {  
  
    //public static void main(String[] args) throws DockerException, InterruptedException, DockerCertificateException {
    //    try (DockerClient docker = DefaultDockerClient.fromEnv().build()) {
    //        // 设置卷挂载
    //        Mount mount = Mount.builder()
    //                .type("bind") // 绑定挂载
    //                .source(new File("E:/桌面/图片/日常/test").getAbsolutePath()) // 宿主机目录
    //                .target("/usr/src/arp/images") // 容器内目录
    //                .build();
    //
    //        // 设置容器配置
    //        ContainerConfig config = ContainerConfig.builder()
    //                .image("jiangshangyi/cancer") // 镜像名
    //                .cmd("python", "/usr/src/app/predict.py", "/usr/src/arp/images/1.jpg") // 启动命令
    //                .build();
    //
    //        // 设置HostConfig以包含卷挂载
    //        HostConfig hostConfig = HostConfig.builder()
    //                .binds(new String[]{mount.toString()}) // 将Mount转换为字符串数组，注意这里可能需要格式化字符串以满足Docker的要求
    //                .build();
    //
    //        // 创建并启动容器
    //        String containerId = docker.createContainer(config).id();
    //        docker.startContainer(containerId);
    //
    //        // 在这里你可以添加逻辑来监控容器状态或等待容器完成
    //
    //        // 容器完成后，你可能想要停止和删除容器（这里省略）
    //
    //    }
    //}





    public static void main(String[] args) {
        try {
            // 创建ProcessBuilder对象
            ProcessBuilder processBuilder = new ProcessBuilder("cmd.exe", "/c", "docker run -e PREDICT_DIRECTORY=/usr/src/arp/images -v D:\\image:/usr/src/arp/images cancerv1");

            // 启动进程
            Process process = processBuilder.start();

            // 读取命令执行结果
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                System.out.println(line);
            }

            // 等待进程结束
            int exitCode = process.waitFor();
            System.out.println("Exited with error code " + exitCode);

        } catch (IOException | InterruptedException e) {
            e.printStackTrace();
        }
    }



}