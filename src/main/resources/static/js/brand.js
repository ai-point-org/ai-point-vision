/**
 * AI Point Vision 统一品牌栏注入
 * 在页面顶部与底部插入品牌信息，不修改既有业务逻辑
 */
(function () {
    if (document.querySelector('.apv-brand-header')) {
        return;
    }

    var headerHtml =
        '<div class="apv-brand-inner">' +
            '<div class="apv-brand-title">' +
                '<span class="apv-brand-cn">AI源点</span>' +
                '<span class="apv-brand-sep">/</span>' +
                '<span class="apv-brand-en">AI Point Vision</span>' +
            '</div>' +
            '<p class="apv-brand-tagline">' +
                'AI能力实验室 | 图像识别、文件OCR、人脸检测与比对、视频理解，一站式AI Demo集合' +
            '</p>' +
        '</div>';

    var footerHtml =
        '<span>AI源点 / AI Point Vision</span>' +
        '<span class="apv-brand-author">作者 zhangjun</span>';

    var header = document.createElement('header');
    header.className = 'apv-brand-header';
    header.setAttribute('role', 'banner');
    header.innerHTML = headerHtml;

    var footer = document.createElement('footer');
    footer.className = 'apv-brand-footer';
    footer.setAttribute('role', 'contentinfo');
    footer.innerHTML = footerHtml;

    document.body.insertBefore(header, document.body.firstChild);
    document.body.appendChild(footer);
})();
