$rootDir = "C:\Users\PC\AndroidStudioProjects\SmartInventorySystem"
$filesToDelete = @(
    "BAO_CAO_CAP_NHAT_KIEN_TRUC_DU_LIEU_RAG.docx",
    "BAO_CAO_KIEN_TRUC_HE_THONG.md",
    "BUG_REPORT_DETAILS.md",
    "CHI_TIET_SUA_BAO_CAO_CHUONG_1_2_3_5.docx",
    "CHI_TIET_SUA_TOAN_BO_UML.docx",
    "HUONG_DAN_CHINH_SUA_BAO_CAO_CHUONG_1_2.docx",
    "HUONG_DAN_CHINH_SUA_BAO_CAO_THEO_DINH_HUONG_HE_THONG.docx",
    "HUONG_DAN_SUA_BAO_CAO_KHOP_DU_AN_VA_DINH_HUONG.docx",
    "PROJECT_STRUCTURE_REPORT.md",
    "TAM_KIEN_TRUC_HE_THONG.md",
    "THIET_KE_CSDL_CHI_TIET_SIS_VA_RAG.docx",
    "create_word_document.ps1",
    "~$ONG_DAN_CHINH_SUA_BAO_CAO_CHUONG_1_2.docx"
)

foreach ($f in $filesToDelete) {
    $fullPath = Join-Path $rootDir $f
    if (Test-Path $fullPath) {
        Remove-Item $fullPath -Force
        Write-Host "Deleted: $f"
    }
}
Write-Host "Cleanup completed!"
