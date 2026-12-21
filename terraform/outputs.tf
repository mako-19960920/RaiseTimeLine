output "s3_bucket" {
  description = "画像を置くバケットの名前。.env の S3_BUCKET に書く"
  value       = aws_s3_bucket.images.bucket
}

output "image_base_url" {
  description = "画像の URL の頭に付ける CloudFront の URL。.env の IMAGE_BASE_URL に書く"
  value       = "https://${aws_cloudfront_distribution.images.domain_name}"
}

output "app_dev_role_arn" {
  description = "開発中の API が使うロール。アカウント番号が入っているので、画面には出さない"
  value       = aws_iam_role.app_dev.arn
  sensitive   = true
}
