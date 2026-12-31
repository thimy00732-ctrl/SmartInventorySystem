# Quy trình Git của repository

## Trạng thái quy định hiện có

Tại thời điểm rà soát, repository không có `CONTRIBUTING`/pull request template hoặc GitHub Actions workflow định nghĩa quy trình nhánh, quy tắc commit, số lượt review hay phát hành. Thư mục `.github/modernize` chứa cấu hình phục vụ công cụ hiện đại hóa, không phải quy định Git Flow của dự án.

Vì vậy tài liệu này không đặt tên nhánh mặc định, không quy định format commit và không giả định tên nhánh mặc định của remote. Tuân theo hướng dẫn của người duy trì dự án nếu có.

## Checklist an toàn trước khi commit

1. Kiểm tra `git status` và diff trước khi sửa; giữ nguyên thay đổi có sẵn của người khác.
2. Tách thay đổi theo mục đích và chỉ stage các file thuộc đúng thay đổi.
3. Chạy kiểm tra phù hợp với module đã sửa. Backend có các task Gradle `test`, `build` và `integrationTest`; Android có task Gradle riêng.
4. Không commit mật khẩu, token, keystore, dữ liệu production hoặc file cấu hình cục bộ chứa bí mật.
5. Trước khi push/merge, xác nhận base branch và quy trình review với người duy trì repository.

## Xác nhận CI

Không có workflow CI được khai báo dưới `.github/workflows` tại lần kiểm tra này. Các lệnh build/test chạy cục bộ không tự chứng minh CI hoặc bảo vệ nhánh đã được cấu hình.