# CloudFront が、署名を付けて S3 を読むための設定（OAC）。これで、S3 を非公開のまま配信できる
resource "aws_cloudfront_origin_access_control" "images" {
  name                              = "${var.project_name}-images"
  description                       = "RaiseTimeLine images"
  origin_access_control_origin_type = "s3"
  signing_behavior                  = "always"
  signing_protocol                  = "sigv4"
}

# AWS が用意している決まりを使う
# - 画像のコピーを持つ時間は、画像を保存するときに付ける Cache-Control（1時間）に従う
data "aws_cloudfront_cache_policy" "optimized" {
  name = "Managed-CachingOptimized"
}

# - ブラウザに、画像を別の種類のファイルとして扱わせない（X-Content-Type-Options: nosniff）などのヘッダーを付ける
data "aws_cloudfront_response_headers_policy" "security" {
  name = "Managed-SecurityHeadersPolicy"
}

# 画像の配信
resource "aws_cloudfront_distribution" "images" {
  comment         = "RaiseTimeLine images"
  enabled         = true
  is_ipv6_enabled = true
  # 日本を含む地域から配信する（一番広い PriceClass_All より安い）
  price_class = "PriceClass_200"

  origin {
    origin_id                = "images"
    domain_name              = aws_s3_bucket.images.bucket_regional_domain_name
    origin_access_control_id = aws_cloudfront_origin_access_control.images.id
  }

  default_cache_behavior {
    target_origin_id           = "images"
    allowed_methods            = ["GET", "HEAD"]
    cached_methods             = ["GET", "HEAD"]
    viewer_protocol_policy     = "https-only"
    cache_policy_id            = data.aws_cloudfront_cache_policy.optimized.id
    response_headers_policy_id = data.aws_cloudfront_response_headers_policy.security.id
  }

  restrictions {
    geo_restriction {
      restriction_type = "none"
    }
  }

  # 独自ドメインは使わず、CloudFront が用意する URL（https://xxxx.cloudfront.net）と証明書を使う
  viewer_certificate {
    cloudfront_default_certificate = true
  }

  tags = {
    Name = "${var.project_name}-images"
  }
}
