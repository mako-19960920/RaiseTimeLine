variable "aws_region" {
  description = "リソースを作るリージョン（東京）"
  type        = string
  default     = "ap-northeast-1"
}

variable "project_name" {
  description = "リソースの名前とタグに付ける、アプリの名前"
  type        = string
  default     = "raisetimeline"
}
