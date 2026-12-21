# 画像（投稿の画像 posts/、アイコン icons/）を置くバケット。
# 名前は世界中で重ならないようにする必要があるので、後ろに Terraform が番号を付ける
resource "aws_s3_bucket" "images" {
  bucket_prefix = "${var.project_name}-images-"

  tags = {
    Name = "${var.project_name}-images"
  }
}

# インターネットへの公開を、すべてブロックする
resource "aws_s3_bucket_public_access_block" "images" {
  bucket = aws_s3_bucket.images.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

# ファイルごとの公開の設定（ACL）を使えなくし、権限をバケットポリシーと IAM だけで決める
resource "aws_s3_bucket_ownership_controls" "images" {
  bucket = aws_s3_bucket.images.id

  rule {
    object_ownership = "BucketOwnerEnforced"
  }
}

# 保存するときに暗号化する（SSE-S3。追加の料金はかからない）
resource "aws_s3_bucket_server_side_encryption_configuration" "images" {
  bucket = aws_s3_bucket.images.id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

data "aws_iam_policy_document" "images_bucket" {
  # 画像を読めるのは、このアプリの CloudFront だけ
  statement {
    sid       = "AllowCloudFrontRead"
    actions   = ["s3:GetObject"]
    resources = ["${aws_s3_bucket.images.arn}/*"]

    principals {
      type        = "Service"
      identifiers = ["cloudfront.amazonaws.com"]
    }

    condition {
      test     = "StringEquals"
      variable = "AWS:SourceArn"
      values   = [aws_cloudfront_distribution.images.arn]
    }
  }

  # 暗号化していない通信（HTTP）は、だれからでも断る
  statement {
    sid       = "DenyInsecureTransport"
    effect    = "Deny"
    actions   = ["s3:*"]
    resources = [aws_s3_bucket.images.arn, "${aws_s3_bucket.images.arn}/*"]

    principals {
      type        = "*"
      identifiers = ["*"]
    }

    condition {
      test     = "Bool"
      variable = "aws:SecureTransport"
      values   = ["false"]
    }
  }
}

resource "aws_s3_bucket_policy" "images" {
  bucket = aws_s3_bucket.images.id
  policy = data.aws_iam_policy_document.images_bucket.json

  # 公開のブロックと同時に変えると、AWS が衝突のエラーを返すことがあるので、順番に行う
  depends_on = [aws_s3_bucket_public_access_block.images]
}
