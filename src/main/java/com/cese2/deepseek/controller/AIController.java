package com.cese2.deepseek.controller;

import com.cese2.deepseek.service.AiService;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * AI控制器
 * 处理与AI相关的所有HTTP请求，包括文件上传、文件识别、问数、图片识别、文生文等
 */
@RestController
@RequestMapping("/ai")
public class AIController {

    /** 默认用户标识，与现有 Demo 接口保持一致 */
    private static final String DEFAULT_USER_ID = "1006827";

    @Autowired
    private AiService aiService;

    /**
     * 上传文件
     * @param file 上传的文件
     * @return 上传结果
     */
    @PostMapping("/upload")
    public ResponseEntity<String> uploadFile(@RequestParam("file") MultipartFile file) {
        return aiService.uploadFile(file, DEFAULT_USER_ID);
    }

    /**
     * 处理文件识别请求
     * @param request 识别请求对象
     * @return 识别结果
     */
    @PostMapping("/process")
    public ResponseEntity<String> processFiles(@RequestBody ProcessRequest request) {
        try {
            String usercode = DEFAULT_USER_ID;
            
            System.out.println("=== 文件识别请求 ===");
            System.out.println("用户: " + usercode);
            System.out.println("查询文本: " + request.getQuery());
            System.out.println("文件ID列表: " + request.getFileIds());
            
            // 调用Dify API进行文件识别
            String result = aiService.processFileWithDify(request.getFileIds(), request.getQuery(), usercode);
            
            // 构建成功响应
            JSONObject response = new JSONObject()
                    .put("success", true)
                    .put("result", result)
                    .put("message", "文件识别完成");
            
            return ResponseEntity.ok(response.toString());
            
        } catch (Exception e) {
            e.printStackTrace();
            
            // 构建错误响应
            JSONObject errorResponse = new JSONObject()
                    .put("success", false)
                    .put("error", "文件识别失败: " + e.getMessage());
            
            return ResponseEntity.status(500).body(errorResponse.toString());
        }
    }


    /**
     * 处理文件识别并自动录入
     * @param request 识别请求对象
     * @return 识别结果
     */
    @PostMapping("/processautoinput")
    public ResponseEntity<String> processautoinput(@RequestBody ProcessRequest request) {
        try {
            String usercode = DEFAULT_USER_ID;

            System.out.println("=== 文件识别请求 ===");
            System.out.println("用户: " + usercode);
            System.out.println("查询文本: " + request.getQuery());
            System.out.println("文件ID列表: " + request.getFileIds());

            // 调用Dify API进行文件识别
            String result = aiService.processFileWithDifyAutoInput(request.getFileIds(), request.getQuery(), usercode);

            // 构建成功响应
            JSONObject response = new JSONObject()
                    .put("success", true)
                    .put("result", result)
                    .put("message", "文件识别完成");

            return ResponseEntity.ok(response.toString());

        } catch (Exception e) {
            e.printStackTrace();

            // 构建错误响应
            JSONObject errorResponse = new JSONObject()
                    .put("success", false)
                    .put("error", "文件识别失败: " + e.getMessage());

            return ResponseEntity.status(500).body(errorResponse.toString());
        }
    }


    /**
     * 文件识别请求实体类
     */
    public static class ProcessRequest {
        private String query;
        private java.util.List<String> fileIds;
        
        public String getQuery() {
            return query;
        }
        
        public void setQuery(String query) {
            this.query = query;
        }
        
        public java.util.List<String> getFileIds() {
            return fileIds;
        }
        
        public void setFileIds(java.util.List<String> fileIds) {
            this.fileIds = fileIds;
        }
    }

    /**
     * 智能问数接口（流式响应）
     * @param request 问数请求对象
     * @param response HTTP响应对象
     */
    @PostMapping(value = "/bi-query", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public void biQuery(@RequestBody BiQueryRequest request, javax.servlet.http.HttpServletResponse response) {
        try {
            String usercode = DEFAULT_USER_ID;
            
            System.out.println("=== 智能问数请求（流式） ===");
            System.out.println("用户: " + usercode);
            System.out.println("查询问题: " + request.getQuery());
            
            // 设置响应头
            response.setContentType("text/event-stream");
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Cache-Control", "no-cache");
            response.setHeader("Connection", "keep-alive");
            
            // 获取Writer用于写入流式响应
            java.io.PrintWriter writer = response.getWriter();
            
            // 调用Dify API进行智能问答（流式）
            aiService.processQueryWithDifyStreaming(request.getQuery(), usercode, writer);
            
            writer.flush();
            
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("智能问答失败: " + e.getMessage());
        }
    }

    /**
     * 智能问数请求实体类
     */
    public static class BiQueryRequest {
        private String query;
        
        public String getQuery() {
            return query;
        }
        
        public void setQuery(String query) {
            this.query = query;
        }
    }

    /**
     * 智能图片识别接口
     * @param request 图片识别请求对象
     * @return 识别结果
     */
    @PostMapping("/image-recognition")
    public ResponseEntity<String> imageRecognition(@RequestBody ImageRecognitionRequest request) {
        try {
            String usercode = DEFAULT_USER_ID;
            
            System.out.println("=== 智能图片识别请求 ===");
            System.out.println("用户: " + usercode);
            System.out.println("查询内容: " + request.getQuery());
            System.out.println("文件ID列表: " + request.getFileIds());
            
            // 调用Dify API进行图片识别
            String result = aiService.processImageWithDify(request.getFileIds(), request.getQuery(), usercode);
            
            // 构建成功响应
            JSONObject response = new JSONObject()
                    .put("success", true)
                    .put("result", result)
                    .put("message", "图片识别完成");
            
            return ResponseEntity.ok(response.toString());
            
        } catch (Exception e) {
            e.printStackTrace();
            
            // 构建错误响应
            JSONObject errorResponse = new JSONObject()
                    .put("success", false)
                    .put("error", "图片识别失败: " + e.getMessage());
            
            return ResponseEntity.status(500).body(errorResponse.toString());
        }
    }

    /**
     * 图片识别请求实体类
     */
    public static class ImageRecognitionRequest {
        private String query;
        private java.util.List<String> fileIds;
        
        public String getQuery() {
            return query;
        }
        
        public void setQuery(String query) {
            this.query = query;
        }
        
        public java.util.List<String> getFileIds() {
            return fileIds;
        }
        
        public void setFileIds(java.util.List<String> fileIds) {
            this.fileIds = fileIds;
        }
    }

    /**
     * 智能招聘 - 生成职位描述接口
     * @param request 职位需求请求对象
     * @return 生成的职位描述
     */
    @PostMapping("/generate-jd")
    public ResponseEntity<String> generateJobDescription(@RequestBody JobDescriptionRequest request) {
        try {
            String usercode = DEFAULT_USER_ID;
            
            System.out.println("=== 生成职位描述请求 ===");
            System.out.println("用户: " + usercode);
            System.out.println("职位需求: " + request.getJobRequirement());
            
            // 调用Dify API进行职位描述生成
            String result = aiService.generateJobDescriptionWithDify(request.getJobRequirement(), usercode);
            
            // 构建成功响应
            JSONObject response = new JSONObject()
                    .put("success", true)
                    .put("result", result)
                    .put("message", "职位描述生成完成");
            
            return ResponseEntity.ok(response.toString());
            
        } catch (Exception e) {
            e.printStackTrace();
            
            // 构建错误响应
            JSONObject errorResponse = new JSONObject()
                    .put("success", false)
                    .put("error", "职位描述生成失败: " + e.getMessage());
            
            return ResponseEntity.status(500).body(errorResponse.toString());
        }
    }

    /**
     * 职位描述生成请求实体类
     */
    public static class JobDescriptionRequest {
        private String jobRequirement;
        
        public String getJobRequirement() {
            return jobRequirement;
        }
        
        public void setJobRequirement(String jobRequirement) {
            this.jobRequirement = jobRequirement;
        }
    }

    /**
     * 智能招聘 - 生成面试题接口
     * @param request 面试题生成请求对象
     * @return 生成的面试题
     */
    @PostMapping("/generate-interview-questions")
    public ResponseEntity<String> generateInterviewQuestions(@RequestBody InterviewQuestionsRequest request) {
        try {
            String usercode = DEFAULT_USER_ID;
            
            System.out.println("=== 生成面试题请求 ===");
            System.out.println("用户: " + usercode);
            System.out.println("职位描述: " + request.getJobDescription());
            System.out.println("面试题类型: " + request.getQuestionType());
            System.out.println("题目数量: " + request.getQuestionCount());
            System.out.println("难度等级: " + request.getDifficulty());
            
            // 调用Dify API进行面试题生成
            String result = aiService.generateInterviewQuestionsWithDify(
                request.getJobDescription(), 
                request.getQuestionType(),
                request.getQuestionCount(),
                request.getDifficulty(),
                usercode
            );
            
            // 构建成功响应
            JSONObject response = new JSONObject()
                    .put("success", true)
                    .put("result", result)
                    .put("message", "面试题生成完成");
            
            return ResponseEntity.ok(response.toString());
            
        } catch (Exception e) {
            e.printStackTrace();
            
            // 构建错误响应
            JSONObject errorResponse = new JSONObject()
                    .put("success", false)
                    .put("error", "面试题生成失败: " + e.getMessage());
            
            return ResponseEntity.status(500).body(errorResponse.toString());
        }
    }

    /**
     * 面试题生成请求实体类
     */
    public static class InterviewQuestionsRequest {
        private String jobDescription;
        private String questionType;
        private Integer questionCount;
        private String difficulty;
        
        public String getJobDescription() {
            return jobDescription;
        }
        
        public void setJobDescription(String jobDescription) {
            this.jobDescription = jobDescription;
        }
        
        public String getQuestionType() {
            return questionType;
        }
        
        public void setQuestionType(String questionType) {
            this.questionType = questionType;
        }
        
        public Integer getQuestionCount() {
            return questionCount;
        }
        
        public void setQuestionCount(Integer questionCount) {
            this.questionCount = questionCount;
        }
        
        public String getDifficulty() {
            return difficulty;
        }
        
        public void setDifficulty(String difficulty) {
            this.difficulty = difficulty;
        }
    }

}
