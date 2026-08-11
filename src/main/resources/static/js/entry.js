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

        // 显示加载状态
        var submitBtn = $(this).find('button[type="submit"]');
        var originalText = submitBtn.html();
        submitBtn.html('<i class="bi bi-hourglass-split"></i> 识别中...').prop('disabled', true);

        // 处理文件上传和文本识别
        processUploadAndRecognition(fileInput, "请解析附件中的甲方、乙方、含税合同金额", submitBtn, originalText);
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
            url: '/difyagent/ai/processautoinput',
            type: 'POST',
            contentType: 'application/json',
            data: JSON.stringify(requestData),
            success: function(response) {
                try {
                    var data = typeof response === 'string' ? JSON.parse(response) : response;

                    if (data.success) {
                        // 解析识别结果并自动填充表单
                        parseAndFillForm(data.result);
                        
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
        // 清空文件输入框
        $('#fileInput').val('');
        
        // 清空所有文本输入框
        $('#partyAInput').val('');
        $('#partyBInput').val('');
        $('#contractAmountInput').val('');
        $('#contractAmountExclTaxInput').val('');
        
        // 隐藏结果显示区域
        $('#resultArea').hide();
        
        // 移除所有提示信息
        $('.alert').remove();
        
        // 重置表单状态
        $('#uploadForm')[0].reset();
        
        console.log('已清空所有输入内容');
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

// 解析识别结果并自动填充表单
function parseAndFillForm(resultText) {
    console.log('开始解析识别结果:', resultText);

    // 检查权限
    if (resultText.trim() === '没有权限') {
        showPermissionError();
        return {};
    }
    
    // 定义解析模式
    var patterns = {
        partyA: /甲方[：:]\s*([^\n]+)/i,
        partyB: /乙方[：:]\s*([^\n]+)/i,
        contractAmount: /合同含税金额[：:]\s*[￥¥]?([0-9,]+(?:\.\d+)?)/i,
        contractAmountExclTax: /合同不含税金额[：:]\s*[￥¥]?([0-9,]+(?:\.\d+)?)/i
    };
    
    var extractedData = {};
    
    // 解析甲方
    var partyAMatch = resultText.match(patterns.partyA);
    if (partyAMatch) {
        extractedData.partyA = partyAMatch[1].trim();
        $('#partyAInput').val(extractedData.partyA);
        console.log('解析到甲方:', extractedData.partyA);
    }
    
    // 解析乙方
    var partyBMatch = resultText.match(patterns.partyB);
    if (partyBMatch) {
        extractedData.partyB = partyBMatch[1].trim();
        $('#partyBInput').val(extractedData.partyB);
        console.log('解析到乙方:', extractedData.partyB);
    }
    
    // 解析合同含税金额
    var amountMatch = resultText.match(patterns.contractAmount);
    if (amountMatch) {
        // 移除逗号并转换为数字
        var amount = amountMatch[1].replace(/,/g, '');
        extractedData.contractAmount = amount;
        $('#contractAmountInput').val(amount);
        console.log('解析到合同含税金额:', amount);
    }
    
    // 解析合同不含税金额
    var amountExclTaxMatch = resultText.match(patterns.contractAmountExclTax);
    if (amountExclTaxMatch) {
        // 移除逗号并转换为数字
        var amountExclTax = amountExclTaxMatch[1].replace(/,/g, '');
        extractedData.contractAmountExclTax = amountExclTax;
        $('#contractAmountExclTaxInput').val(amountExclTax);
        console.log('解析到合同不含税金额:', amountExclTax);
    }
    
    // 显示解析结果提示
    if (Object.keys(extractedData).length > 0) {
        showParseResult(extractedData);
    }
    
    return extractedData;
}

// 显示解析结果提示
function showParseResult(extractedData) {
    var message = '已自动填充以下信息：<br>';
    
    if (extractedData.partyA) {
        message += '• 甲方：' + extractedData.partyA + '<br>';
    }
    if (extractedData.partyB) {
        message += '• 乙方：' + extractedData.partyB + '<br>';
    }
    if (extractedData.contractAmount) {
        message += '• 合同含税金额：' + extractedData.contractAmount + '<br>';
    }
    if (extractedData.contractAmountExclTax) {
        message += '• 合同不含税金额：' + extractedData.contractAmountExclTax + '<br>';
    }
    
    // 显示提示信息
    var alertHtml = '<div class="alert alert-info alert-dismissible fade show" role="alert">' +
        '<i class="bi bi-info-circle"></i> ' + message +
        '<button type="button" class="btn-close" data-bs-dismiss="alert"></button>' +
        '</div>';
    
    // 在表单上方显示提示
    $('#uploadForm').before(alertHtml);
    
   
}


// 显示权限错误提示
function showPermissionError() {
    var alertHtml = '<div class="alert alert-warning alert-dismissible fade show" role="alert">' +
        '<i class="bi bi-exclamation-triangle"></i> ' +
        '<strong>权限不足！</strong> 您没有权限访问此功能，请联系管理员获取相应权限。' +
        '<button type="button" class="btn-close" data-bs-dismiss="alert"></button>' +
        '</div>';
    
    // 在表单上方显示提示
    $('#uploadForm').before(alertHtml);
    
    
    
    console.log('用户权限不足，显示权限错误提示');
}
  