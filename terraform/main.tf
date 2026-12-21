# RaiseTimeLine の AWS の構成。
# 今は、画像の保存と配信に使うもの（S3・CloudFront・IAM）だけを作る。
# VPC・EC2・RDS・ALB などは、デプロイするときに足す（docs/infrastructure.md）

terraform {
  required_version = ">= 1.10"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }
}

provider "aws" {
  region = var.aws_region

  # どのリソースにも付くタグ。AWS の画面で、このアプリのものだと分かるようにする
  default_tags {
    tags = {
      Project   = var.project_name
      ManagedBy = "terraform"
    }
  }
}

# Terraform を動かしている人（IAM ユーザー）。アカウント番号をコードに書かずに済むよう、AWS に聞いて使う
data "aws_caller_identity" "current" {}
