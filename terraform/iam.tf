# API に許すのは、画像を置く2つのフォルダへの保存と削除だけ。
# 読むのは CloudFront なので、API には読む権限も、一覧を見る権限も付けない
data "aws_iam_policy_document" "images_write" {
  statement {
    sid     = "WriteImages"
    actions = ["s3:PutObject", "s3:DeleteObject"]
    resources = [
      "${aws_s3_bucket.images.arn}/posts/*",
      "${aws_s3_bucket.images.arn}/icons/*",
    ]
  }
}

resource "aws_iam_policy" "images_write" {
  name        = "${var.project_name}-images-write"
  description = "Put and delete images for RaiseTimeLine"
  policy      = data.aws_iam_policy_document.images_write.json
}

# 開発中（PC）の API が使うロール。Terraform を動かした IAM ユーザーだけが、このロールになれる。
# ロールになると、管理者の権限は無くなり、上の権限だけになる。1時間で切れる一時的な鍵を使うので、鍵のファイルは作らない。
# EC2 に置くときは、EC2 用のロールを作り、同じポリシー（images_write）を付ける
data "aws_iam_policy_document" "app_dev_trust" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "AWS"
      identifiers = [data.aws_caller_identity.current.arn]
    }
  }
}

resource "aws_iam_role" "app_dev" {
  name               = "${var.project_name}-app-dev"
  description        = "Role for the RaiseTimeLine API on a developer PC"
  assume_role_policy = data.aws_iam_policy_document.app_dev_trust.json
}

resource "aws_iam_role_policy_attachment" "app_dev_images_write" {
  role       = aws_iam_role.app_dev.name
  policy_arn = aws_iam_policy.images_write.arn
}
