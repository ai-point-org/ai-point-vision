package com.cese2.deepseek.service;

import com.cese2.deepseek.config.AiProperties;
import okhttp3.*;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import okhttp3.MediaType;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * AI服务类
 * 提供与 Dify 交互的各种功能，包括：
 * 1. 文件上传
 * 2. 文件识别 / 智能录入
 * 3. 智能问数（流式）
 * 4. 图片识别、文生文
 */
@Service
public class AiService {

    @Autowired
    private AiProperties aiProperties;

    private final OkHttpClient client1 = new OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.MINUTES)  // 连接超时60分钟
            .readTimeout(60, TimeUnit.MINUTES)     // 读取超时60分钟
            .writeTimeout(60, TimeUnit.MINUTES)    // 写入超时60分钟
            .build();


    /**
     * 上传文件到Dify API
     * @param file 要上传的文件
     * @param userId 用户ID
     * @return 上传响应，包含文件ID
     */
    public ResponseEntity<String> uploadFile(MultipartFile file, String userId) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body("{\"error\": \"文件为空\"}");
        }

        OkHttpClient client = new OkHttpClient();

        // 构建multipart/form-data请求体
        MultipartBody.Builder builder = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("user", userId);

        try {
            // 根据文件类型设置正确的MediaType
            MediaType mediaType = MediaType.parse("application/octet-stream");
            String fileName = file.getOriginalFilename();
            if (fileName != null) {
                String extension = fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();
                switch (extension) {
                    case "pdf":
                        mediaType = MediaType.parse("application/pdf");
                        break;
                    case "doc":
                    case "docx":
                        mediaType = MediaType.parse("application/msword");
                        break;
                    case "xls":
                    case "xlsx":
                        mediaType = MediaType.parse("application/vnd.ms-excel");
                        break;
                    case "txt":
                        mediaType = MediaType.parse("text/plain");
                        break;
                    case "jpg":
                    case "jpeg":
                        mediaType = MediaType.parse("image/jpeg");
                        break;
                    case "png":
                        mediaType = MediaType.parse("image/png");
                        break;
                }
            }

            builder.addFormDataPart(
                    "file",
                    fileName,
                    okhttp3.RequestBody.create(
                            file.getBytes(),
                            mediaType
                    )
            );
        } catch (IOException e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body("{\"error\": \"读取文件失败: " + e.getMessage() + "\"}");
        }

        MultipartBody requestBody = builder.build();
        
        // 调用Dify API（地址与 Key 来自 application.properties）
        Request request = new Request.Builder()
                .url(aiProperties.getFilesUploadUrl())
                .post(requestBody)
                .addHeader("Authorization", "Bearer " + aiProperties.getFileValidApiKey())
                .build();

        try (Response response = client.newCall(request).execute()) {
            String responseBody = response.body().string();
            
            if (!response.isSuccessful()) {
                return ResponseEntity.status(response.code())
                        .body("{\"error\": \"上传失败: " + response.message() + "\", \"details\": \"" + responseBody + "\"}");
            }
            
            // 解析响应获取文件ID
            try {
                JSONObject jsonResponse = new JSONObject(responseBody);
                String fileId = jsonResponse.getString("id");
                String fileName = jsonResponse.getString("name");
                long fileSize = jsonResponse.getLong("size");
                
                System.out.println("文件上传成功 - ID: " + fileId + ", 文件名: " + fileName + ", 大小: " + fileSize + " bytes");
                
                // 返回包含文件ID的响应
                JSONObject result = new JSONObject()
                        .put("success", true)
                        .put("fileId", fileId)
                        .put("fileName", fileName)
                        .put("fileSize", fileSize)
                        .put("message", "文件上传成功");
                
                return ResponseEntity.ok(result.toString());
            } catch (Exception e) {
                e.printStackTrace();
                return ResponseEntity.status(500)
                        .body("{\"error\": \"解析响应失败: " + e.getMessage() + "\"}");
            }
        } catch (IOException e) {
            e.printStackTrace();
            return ResponseEntity.status(500)
                    .body("{\"error\": \"上传文件到Dify失败: " + e.getMessage() + "\"}");
        }
    }

    /**
     * 调用Dify chat-messages接口进行文件识别
     * @param fileIds 文件ID列表
     * @param query 查询文本
     * @param userId 用户ID
     * @return 识别结果
     * @throws IOException 网络请求异常
     */
    public String processFileWithDify(java.util.List<String> fileIds, String query, String userId) throws IOException {
        String url = aiProperties.getChatMessagesUrl();
        
        // 构建请求体
        JSONObject jsonBody = new JSONObject();
        
        // 构建inputs对象
        JSONObject inputs = new JSONObject();
        
        // 如果有文件ID，添加文件信息
        if (fileIds != null && !fileIds.isEmpty()) {
            // 只处理第一个文件ID，因为API可能只支持单个文件
            String fileId = fileIds.get(0);
            JSONObject fileObject = new JSONObject()
                    .put("type", "document")
                    .put("transfer_method", "local_file")
                    .put("upload_file_id", fileId);
            
            inputs.put("sys_file", fileObject);
            
            // 如果有多个文件，在日志中记录
            if (fileIds.size() > 1) {
                System.out.println("注意：检测到多个文件ID，但API可能只支持单个文件。使用第一个文件ID: " + fileId);
                System.out.println("其他文件ID: " + fileIds.subList(1, fileIds.size()));
            }
        }
        
        jsonBody.put("inputs", inputs);
        jsonBody.put("query", query != null ? query : "");
        jsonBody.put("response_mode", "blocking");
        jsonBody.put("conversation_id", "");
        jsonBody.put("user", userId);
        
        System.out.println("=== Dify API请求详情 ===");
        System.out.println("URL: " + url);
        System.out.println("用户ID: " + userId);
        System.out.println("查询文本: " + query);
        System.out.println("文件ID列表: " + fileIds);
        System.out.println("请求体: " + jsonBody.toString(2)); // 格式化输出
        
        // 构建请求
        okhttp3.RequestBody body = okhttp3.RequestBody.create(
                jsonBody.toString(),
                MediaType.parse("application/json; charset=utf-8")
        );
        
        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + aiProperties.getFileValidApiKey())
                .header("Content-Type", "application/json")
                .post(body)
                .build();
        
        // 发送请求并返回响应内容
        try (Response response = client1.newCall(request).execute()) {
            ResponseBody responseBody = response.body();
            String responseString = responseBody != null ? responseBody.string() : "";
            
            System.out.println("Dify API响应状态: " + response.code() + " " + response.message());
            System.out.println("Dify API响应内容: " + responseString);
            
            if (!response.isSuccessful()) {
                // 返回详细的错误信息
                String errorMsg = "Dify API请求失败: " + response.code() + " " + response.message();
                if (!responseString.isEmpty()) {
                    errorMsg += "\n响应内容: " + responseString;
                }
                throw new IOException(errorMsg);
            }
            
            // 解析响应
            if (!responseString.isEmpty()) {
                try {
                    JSONObject jsonResponse = new JSONObject(responseString);
                    if (jsonResponse.has("answer")) {
                        return jsonResponse.getString("answer");
                    } else if (jsonResponse.has("message")) {
                        return jsonResponse.getString("message");
                    } else if (jsonResponse.has("data")) {
                        // 有些API返回数据在data字段中
                        Object data = jsonResponse.get("data");
                        return data.toString();
                    } else {
                        return responseString; // 返回完整响应
                    }
                } catch (Exception e) {
                    System.err.println("解析JSON响应失败: " + e.getMessage());
                    return responseString; // 返回原始响应
                }
            } else {
                return "API调用成功，但无响应内容";
            }
        }
    }


    /**
     * 调用Dify chat-messages接口进行文件识别
     * @param fileIds 文件ID列表
     * @param query 查询文本
     * @param userId 用户ID
     * @return 识别结果
     * @throws IOException 网络请求异常
     */
    public String processFileWithDifyAutoInput(java.util.List<String> fileIds, String query, String userId) throws IOException {
        String url = aiProperties.getChatMessagesUrl();

        // 构建请求体
        JSONObject jsonBody = new JSONObject();

        // 构建inputs对象
        JSONObject inputs = new JSONObject();

        // 如果有文件ID，添加文件信息
        if (fileIds != null && !fileIds.isEmpty()) {
            // 只处理第一个文件ID，因为API可能只支持单个文件
            String fileId = fileIds.get(0);
            JSONObject fileObject = new JSONObject()
                    .put("type", "document")
                    .put("transfer_method", "local_file")
                    .put("upload_file_id", fileId);

            inputs.put("sys_file", fileObject);

            // 如果有多个文件，在日志中记录
            if (fileIds.size() > 1) {
                System.out.println("注意：检测到多个文件ID，但API可能只支持单个文件。使用第一个文件ID: " + fileId);
                System.out.println("其他文件ID: " + fileIds.subList(1, fileIds.size()));
            }
        }

        jsonBody.put("inputs", inputs);
        jsonBody.put("query", query != null ? query : "");
        jsonBody.put("response_mode", "blocking");
        jsonBody.put("conversation_id", "");
        jsonBody.put("user", userId);

        System.out.println("=== Dify API请求详情 ===");
        System.out.println("URL: " + url);
        System.out.println("用户ID: " + userId);
        System.out.println("查询文本: " + query);
        System.out.println("文件ID列表: " + fileIds);
        System.out.println("请求体: " + jsonBody.toString(2)); // 格式化输出

        // 构建请求
        okhttp3.RequestBody body = okhttp3.RequestBody.create(
                jsonBody.toString(),
                MediaType.parse("application/json; charset=utf-8")
        );

        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + aiProperties.getAutoInputApiKey())
                .header("Content-Type", "application/json")
                .post(body)
                .build();

        // 发送请求并返回响应内容
        try (Response response = client1.newCall(request).execute()) {
            ResponseBody responseBody = response.body();
            String responseString = responseBody != null ? responseBody.string() : "";

            System.out.println("Dify API响应状态: " + response.code() + " " + response.message());
            System.out.println("Dify API响应内容: " + responseString);

            if (!response.isSuccessful()) {
                // 返回详细的错误信息
                String errorMsg = "Dify API请求失败: " + response.code() + " " + response.message();
                if (!responseString.isEmpty()) {
                    errorMsg += "\n响应内容: " + responseString;
                }
                throw new IOException(errorMsg);
            }

            // 解析响应
            if (!responseString.isEmpty()) {
                try {
                    JSONObject jsonResponse = new JSONObject(responseString);
                    if (jsonResponse.has("answer")) {
                        return jsonResponse.getString("answer");
                    } else if (jsonResponse.has("message")) {
                        return jsonResponse.getString("message");
                    } else if (jsonResponse.has("data")) {
                        // 有些API返回数据在data字段中
                        Object data = jsonResponse.get("data");
                        return data.toString();
                    } else {
                        return responseString; // 返回完整响应
                    }
                } catch (Exception e) {
                    System.err.println("解析JSON响应失败: " + e.getMessage());
                    return responseString; // 返回原始响应
                }
            } else {
                return "API调用成功，但无响应内容";
            }
        }
    }





    /**
     * 调用Dify接口进行智能问答（流式响应）
     * @param query 用户问题
     * @param userId 用户ID
     * @param responseWriter 用于写入流式响应的Writer
     * @throws IOException 网络请求异常
     */
    public void processQueryWithDifyStreaming(String query, String userId, java.io.Writer responseWriter) throws IOException {
        String url = aiProperties.getBiChatMessagesUrl();

        // 构建请求体
        JSONObject jsonBody = new JSONObject();
        jsonBody.put("inputs", new JSONObject()); // 空的inputs对象
        jsonBody.put("query", query != null ? query : "");
        jsonBody.put("response_mode", "streaming");
        jsonBody.put("conversation_id", "");
        jsonBody.put("user", userId);

        System.out.println("=== Dify 智能问数 API请求详情 ===");
        System.out.println("URL: " + url);
        System.out.println("用户ID: " + userId);
        System.out.println("查询问题: " + query);
        System.out.println("请求体: " + jsonBody.toString(2)); // 格式化输出

        // 构建请求
        okhttp3.RequestBody body = okhttp3.RequestBody.create(
                jsonBody.toString(),
                MediaType.parse("application/json; charset=utf-8")
        );

        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + aiProperties.getBiApiKey())
                .header("Content-Type", "application/json")
                .post(body)
                .build();

        // 发送请求并处理流式响应
        try (Response response = client1.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String errorMsg = "Dify 智能问数 API请求失败: " + response.code() + " " + response.message();
                System.err.println(errorMsg);
                responseWriter.write("data: " + new JSONObject().put("error", errorMsg).toString() + "\n\n");
                responseWriter.flush();
                throw new IOException(errorMsg);
            }

            ResponseBody responseBody = response.body();
            if (responseBody == null) {
                responseWriter.write("data: " + new JSONObject().put("error", "响应体为空").toString() + "\n\n");
                responseWriter.flush();
                return;
            }

            // 读取流式响应
            java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(responseBody.byteStream(), java.nio.charset.StandardCharsets.UTF_8)
            );

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("data: ")) {
                    String data = line.substring(6).trim();
                    
                    // 跳过空行
                    if (data.isEmpty()) {
                        continue;
                    }

                    System.out.println("收到流式数据: " + data);

                    try {
                        JSONObject jsonData = new JSONObject(data);
                        
                        // 转发给前端
                        responseWriter.write("data: " + jsonData.toString() + "\n\n");
                        responseWriter.flush();
                        
                    } catch (Exception e) {
                        System.err.println("解析流式数据失败: " + e.getMessage());
                    }
                }
            }

            // 发送结束标记
            responseWriter.write("data: [DONE]\n\n");
            responseWriter.flush();

        } catch (Exception e) {
            System.err.println("处理流式响应异常: " + e.getMessage());
            e.printStackTrace();
            throw new IOException("处理流式响应异常: " + e.getMessage());
        }
    }

    /**
     * 调用Dify接口进行图片识别
     * @param fileIds 图片文件ID列表
     * @param query 识别查询内容
     * @param userId 用户ID
     * @return 识别结果
     * @throws IOException 网络请求异常
     */
    public String processImageWithDify(java.util.List<String> fileIds, String query, String userId) throws IOException {
        String url = aiProperties.getChatMessagesUrl();
        
        // 构建请求体
        JSONObject jsonBody = new JSONObject();
        
        // 构建inputs对象
        JSONObject inputs = new JSONObject();
        
        // 如果有文件ID，添加图片文件信息
        if (fileIds != null && !fileIds.isEmpty()) {
            // 只处理第一个文件ID，因为API可能只支持单个文件
            String fileId = fileIds.get(0);
            JSONObject fileObject = new JSONObject()
                    .put("type", "image")  // 图片类型
                    .put("transfer_method", "local_file")
                    .put("upload_file_id", fileId);
            
            inputs.put("imageUrl", fileObject);
            
            // 如果有多个文件，在日志中记录
            if (fileIds.size() > 1) {
                System.out.println("注意：检测到多个图片文件ID，但API可能只支持单个文件。使用第一个文件ID: " + fileId);
                System.out.println("其他文件ID: " + fileIds.subList(1, fileIds.size()));
            }
        }
        
        jsonBody.put("inputs", inputs);
        jsonBody.put("query", query != null ? query : "请识别这张图片的内容");
        jsonBody.put("response_mode", "blocking");
        jsonBody.put("conversation_id", "");
        jsonBody.put("user", userId);
        
        System.out.println("=== Dify 图片识别 API请求详情 ===");
        System.out.println("URL: " + url);
        System.out.println("用户ID: " + userId);
        System.out.println("识别查询: " + query);
        System.out.println("图片文件ID列表: " + fileIds);
        System.out.println("请求体: " + jsonBody.toString(2)); // 格式化输出
        
        // 构建请求
        okhttp3.RequestBody body = okhttp3.RequestBody.create(
                jsonBody.toString(),
                MediaType.parse("application/json; charset=utf-8")
        );
        
        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + aiProperties.getImageApiKey())
                .header("Content-Type", "application/json")
                .post(body)
                .build();
        
        // 发送请求并返回响应内容
        try (Response response = client1.newCall(request).execute()) {
            ResponseBody responseBody = response.body();
            String responseString = responseBody != null ? responseBody.string() : "";
            
            System.out.println("Dify 图片识别 API响应状态: " + response.code() + " " + response.message());
            System.out.println("Dify 图片识别 API响应内容: " + responseString);
            
            if (!response.isSuccessful()) {
                // 返回详细的错误信息
                String errorMsg = "Dify 图片识别 API请求失败: " + response.code() + " " + response.message();
                if (!responseString.isEmpty()) {
                    errorMsg += "\n响应内容: " + responseString;
                }
                throw new IOException(errorMsg);
            }
            
            // 解析响应
            if (!responseString.isEmpty()) {
                try {
                    JSONObject jsonResponse = new JSONObject(responseString);
                    
                    // 尝试从不同可能的字段获取答案
                    if (jsonResponse.has("answer")) {
                        return jsonResponse.getString("answer");
                    } else if (jsonResponse.has("message")) {
                        return jsonResponse.getString("message");
                    } else if (jsonResponse.has("data")) {
                        // 有些API返回数据在data字段中
                        Object data = jsonResponse.get("data");
                        return data.toString();
                    } else {
                        return responseString; // 返回完整响应
                    }
                } catch (Exception e) {
                    System.err.println("解析JSON响应失败: " + e.getMessage());
                    return responseString; // 返回原始响应
                }
            } else {
                return "API调用成功，但无响应内容";
            }
        }
    }

    /**
     * 调用Dify接口生成职位描述
     * @param jobRequirement 职位需求描述
     * @param userId 用户ID
     * @return 生成的职位描述
     * @throws IOException 网络请求异常
     */
    public String generateJobDescriptionWithDify(String jobRequirement, String userId) throws IOException {
        String url = aiProperties.getChatMessagesUrl();
        
        // 构建请求体
        JSONObject jsonBody = new JSONObject();
        jsonBody.put("inputs", new JSONObject()); // 空的inputs对象
        
        // 构建专门用于生成JD的查询内容
        String query = "请根据以下需求生成一份完整的职位描述(JD):“" + jobRequirement + "“。请包含职位名称、职位要求、工作内容、薪资待遇等完整信息。";
        
        jsonBody.put("query", query);
        jsonBody.put("response_mode", "blocking");
        jsonBody.put("conversation_id", "");
        jsonBody.put("user", userId);
        
        System.out.println("=== Dify 生成职位描述 API请求详情 ===");
        System.out.println("URL: " + url);
        System.out.println("用户ID: " + userId);
        System.out.println("职位需求: " + jobRequirement);
        System.out.println("查询内容: " + query);
        System.out.println("请求体: " + jsonBody.toString(2)); // 格式化输出
        
        // 构建请求
        okhttp3.RequestBody body = okhttp3.RequestBody.create(
                jsonBody.toString(),
                MediaType.parse("application/json; charset=utf-8")
        );
        
        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + aiProperties.getRecruitmentApiKey())
                .header("Content-Type", "application/json")
                .post(body)
                .build();
        
        // 发送请求并返回响应内容
        try (Response response = client1.newCall(request).execute()) {
            ResponseBody responseBody = response.body();
            String responseString = responseBody != null ? responseBody.string() : "";
            
            System.out.println("Dify 生成职位描述 API响应状态: " + response.code() + " " + response.message());
            System.out.println("Dify 生成职位描述 API响应内容: " + responseString);
            
            if (!response.isSuccessful()) {
                // 返回详细的错误信息
                String errorMsg = "Dify 生成职位描述 API请求失败: " + response.code() + " " + response.message();
                if (!responseString.isEmpty()) {
                    errorMsg += "\n响应内容: " + responseString;
                }
                throw new IOException(errorMsg);
            }
            
            // 解析响应
            if (!responseString.isEmpty()) {
                try {
                    JSONObject jsonResponse = new JSONObject(responseString);
                    
                    // 尝试从不同可能的字段获取答案
                    if (jsonResponse.has("answer")) {
                        return jsonResponse.getString("answer");
                    } else if (jsonResponse.has("message")) {
                        return jsonResponse.getString("message");
                    } else if (jsonResponse.has("data")) {
                        // 有些API返回数据在data字段中
                        Object data = jsonResponse.get("data");
                        return data.toString();
                    } else {
                        return responseString; // 返回完整响应
                    }
                } catch (Exception e) {
                    System.err.println("解析JSON响应失败: " + e.getMessage());
                    return responseString; // 返回原始响应
                }
            } else {
                return "API调用成功，但无响应内容";
            }
        }
    }

    /**
     * 调用Dify接口生成面试题
     * @param jobDescription 职位描述
     * @param questionType 面试题类型
     * @param questionCount 题目数量
     * @param difficulty 难度等级
     * @param userId 用户ID
     * @return 生成的面试题
     * @throws IOException 网络请求异常
     */
    public String generateInterviewQuestionsWithDify(String jobDescription, String questionType, Integer questionCount, String difficulty, String userId) throws IOException {
        String url = aiProperties.getChatMessagesUrl();
        
        // 构建请求体
        JSONObject jsonBody = new JSONObject();
        jsonBody.put("inputs", new JSONObject()); // 空的inputs对象
        
        // 构建专门用于生成面试题的查询内容
        String query = String.format(
            "请根据以下职位描述生成%s面试题，难度为%s，题目数量%d道。\n\n职位描述：%s\n\n请按照以下格式返回：\n1. 问题类型：[类型]\n问题：[具体问题]\n\n2. 问题类型：[类型]\n问题：[具体问题]\n\n以此类推...",
            questionType,
            difficulty,
            questionCount,
            jobDescription
        );
        
        jsonBody.put("query", query);
        jsonBody.put("response_mode", "blocking");
        jsonBody.put("conversation_id", "");
        jsonBody.put("user", userId);
        
        System.out.println("=== Dify 生成面试题 API请求详情 ===");
        System.out.println("URL: " + url);
        System.out.println("用户ID: " + userId);
        System.out.println("面试题类型: " + questionType);
        System.out.println("题目数量: " + questionCount);
        System.out.println("难度等级: " + difficulty);
        System.out.println("查询内容: " + query);
        System.out.println("请求体: " + jsonBody.toString(2)); // 格式化输出
        
        // 构建请求
        okhttp3.RequestBody body = okhttp3.RequestBody.create(
                jsonBody.toString(),
                MediaType.parse("application/json; charset=utf-8")
        );
        
        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + aiProperties.getRecruitmentApiKey())
                .header("Content-Type", "application/json")
                .post(body)
                .build();
        
        // 发送请求并返回响应内容
        try (Response response = client1.newCall(request).execute()) {
            ResponseBody responseBody = response.body();
            String responseString = responseBody != null ? responseBody.string() : "";
            
            System.out.println("Dify 生成面试题 API响应状态: " + response.code() + " " + response.message());
            System.out.println("Dify 生成面试题 API响应内容: " + responseString);
            
            if (!response.isSuccessful()) {
                // 返回详细的错误信息
                String errorMsg = "Dify 生成面试题 API请求失败: " + response.code() + " " + response.message();
                if (!responseString.isEmpty()) {
                    errorMsg += "\n响应内容: " + responseString;
                }
                throw new IOException(errorMsg);
            }
            
            // 解析响应
            if (!responseString.isEmpty()) {
                try {
                    JSONObject jsonResponse = new JSONObject(responseString);
                    
                    // 尝试从不同可能的字段获取答案
                    if (jsonResponse.has("answer")) {
                        return jsonResponse.getString("answer");
                    } else if (jsonResponse.has("message")) {
                        return jsonResponse.getString("message");
                    } else if (jsonResponse.has("data")) {
                        // 有些API返回数据在data字段中
                        Object data = jsonResponse.get("data");
                        return data.toString();
                    } else {
                        return responseString; // 返回完整响应
                    }
                } catch (Exception e) {
                    System.err.println("解析JSON响应失败: " + e.getMessage());
                    return responseString; // 返回原始响应
                }
            } else {
                return "API调用成功，但无响应内容";
            }
        }
    }


}

