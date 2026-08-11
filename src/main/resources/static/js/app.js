/**
 * 应用程序主JavaScript文件
 * 包含jQuery和Bootstrap相关的初始化代码
 */

$(document).ready(function() {
    console.log('jQuery和Bootstrap已加载完成');
    
    // 初始化Bootstrap工具提示
    var tooltipTriggerList = [].slice.call(document.querySelectorAll('[data-bs-toggle="tooltip"]'));
    var tooltipList = tooltipTriggerList.map(function (tooltipTriggerEl) {
        return new bootstrap.Tooltip(tooltipTriggerEl);
    });
    
    // 初始化Bootstrap弹出框
    var popoverTriggerList = [].slice.call(document.querySelectorAll('[data-bs-toggle="popover"]'));
    var popoverList = popoverTriggerList.map(function (popoverTriggerEl) {
        return new bootstrap.Popover(popoverTriggerEl);
    });
    
    // 表单提交处理
    $('#uploadForm').on('submit', function(e) {
        e.preventDefault();
        
        var fileInput = $('#fileInput')[0];
        var textInput = $('#textInput').val().trim();
        
        // 检查是否有文件或文本输入
        if (fileInput.files.length === 0 && textInput === '') {
            alert('请选择文件或输入文本内容！');
            return;
        }
        
        // 显示加载状态
        var submitBtn = $(this).find('button[type="submit"]');
        var originalText = submitBtn.html();
        submitBtn.html('<i class="bi bi-hourglass-split"></i> 识别中...').prop('disabled', true);
        
        // 处理文件上传和文本识别
        processUploadAndRecognition(fileInput, textInput, submitBtn, originalText);
    });
    
    // 处理文件上传和识别
    function processUploadAndRecognition(fileInput, textInput, submitBtn, originalText) {
        var fileIds = [];
        var fileCount = fileInput.files.length;
        var processedFiles = 0;
        
        // 如果有文件，先上传文件
        if (fileCount > 0) {
            for (var i = 0; i < fileCount; i++) {
                var file = fileInput.files[i];
                uploadSingleFile(file, function(success, data) {
                    processedFiles++;
                    
                    if (success) {
                        fileIds.push(data.fileId);
                        console.log('文件上传成功:', data.fileName, 'ID:', data.fileId);
                    } else {
                        console.error('文件上传失败:', data.error);
                        alert('文件上传失败: ' + data.error);
                    }
                    
                    // 所有文件处理完成后，进行识别
                    if (processedFiles === fileCount) {
                        performRecognition(fileIds, textInput, submitBtn, originalText);
                    }
                });
            }
        } else {
            // 没有文件，直接进行文本识别
            performRecognition([], textInput, submitBtn, originalText);
        }
    }
    
    // 上传单个文件
    function uploadSingleFile(file, callback) {
        var formData = new FormData();
        formData.append('file', file);
        
        $.ajax({
            url: '/difyagent/ai/upload',
            type: 'POST',
            data: formData,
            processData: false,
            contentType: false,
            success: function(response) {
                try {
                    var data = typeof response === 'string' ? JSON.parse(response) : response;
                    if (data.success) {
                        callback(true, data);
                    } else {
                        callback(false, {error: data.error || '上传失败'});
                    }
                } catch (e) {
                    callback(false, {error: '响应解析失败'});
                }
            },
            error: function(xhr, status, error) {
                callback(false, {error: '网络请求失败: ' + error});
            }
        });
    }
    
    // 执行识别
    function performRecognition(fileIds, textInput, submitBtn, originalText) {
        // 构建识别请求数据
        var requestData = {
            query: textInput,
            fileIds: fileIds
        };
        
        console.log('发送识别请求:', requestData);
        
        // 调用新的文件识别接口
        $.ajax({
            url: '/difyagent/ai/process',
            type: 'POST',
            contentType: 'application/json',
            data: JSON.stringify(requestData),
            success: function(response) {
                try {
                    var data = typeof response === 'string' ? JSON.parse(response) : response;
                    
                    if (data.success) {
                        // 显示识别结果
                        var resultText = '<h6>识别结果：</h6>';
                        
                        // 处理换行符，将\n转换为<br>
                        var formattedResult = data.result.replace(/\n/g, '<br>');
                        
                        resultText += '<div class="mt-2 p-3 bg-light rounded">' + formattedResult + '</div>';
                        
                        if (fileIds.length > 0) {
                            resultText += '<hr><small class="text-muted">已处理文件ID: ' + fileIds.join(', ') + '</small>';
                        }
                        
                        $('#resultContent').html(resultText);
                        $('#resultArea').show();
                    } else {
                        $('#resultContent').html('<div class="alert alert-danger">识别失败: ' + (data.error || '未知错误') + '</div>');
                        $('#resultArea').show();
                    }
                } catch (e) {
                    console.error('解析响应失败:', e);
                    $('#resultContent').html('<div class="alert alert-danger">响应解析失败</div>');
                    $('#resultArea').show();
                }
            },
            error: function(xhr, status, error) {
                console.error('识别请求失败:', xhr.responseText);
                var errorMsg = '识别失败: ' + error;
                if (xhr.responseText) {
                    try {
                        var errorData = JSON.parse(xhr.responseText);
                        errorMsg = errorData.error || errorMsg;
                    } catch (e) {
                        errorMsg = xhr.responseText;
                    }
                }
                $('#resultContent').html('<div class="alert alert-danger">' + errorMsg + '</div>');
                $('#resultArea').show();
            },
            complete: function() {
                // 恢复按钮状态
                submitBtn.html(originalText).prop('disabled', false);
            }
        });
    }
    
    // 清空按钮处理
    $('#clearBtn').on('click', function() {
        $('#fileInput').val('');
        $('#resultArea').hide();
    });
    
    // 文件选择变化时的处理
    $('#fileInput').on('change', function() {
        var files = this.files;
        if (files.length > 0) {
            console.log('已选择 ' + files.length + ' 个文件');
            // 可以在这里添加文件预览功能
        }
    });

     // 智能识别并录入按钮处理
     $('#smartEntryBtn').on('click', function() {
        // 打开新的智能录入页面
        window.open('/difyagent/smart-entry.html', '_blank');
    });
});
