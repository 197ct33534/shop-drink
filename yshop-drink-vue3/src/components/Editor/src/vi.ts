import { i18nAddResources } from '@wangeditor/editor'

i18nAddResources('vi', {
  editor: { more: 'Thêm', justify: 'Căn lề', indent: 'Thụt lề', image: 'Ảnh', video: 'Video' },
  common: { ok: 'Xác nhận', delete: 'Xóa', enter: 'Nhập' },
  blockQuote: { title: 'Trích dẫn' },
  codeBlock: { title: 'Khối mã' },
  color: { color: 'Màu chữ', bgColor: 'Màu nền', default: 'Màu mặc định', clear: 'Xóa màu nền' },
  divider: { title: 'Đường phân cách' },
  emotion: { title: 'Biểu tượng cảm xúc' },
  fontSize: { title: 'Cỡ chữ', default: 'Mặc định' },
  fontFamily: { title: 'Phông chữ', default: 'Mặc định' },
  fullScreen: { title: 'Toàn màn hình' },
  header: { title: 'Tiêu đề', text: 'Văn bản thường' },
  image: {
    netImage: 'Ảnh từ URL',
    delete: 'Xóa ảnh',
    edit: 'Sửa ảnh',
    viewLink: 'Xem liên kết',
    src: 'URL ảnh',
    desc: 'Mô tả',
    link: 'Liên kết ảnh'
  },
  indent: { decrease: 'Giảm thụt lề', increase: 'Tăng thụt lề' },
  justify: { left: 'Căn trái', right: 'Căn phải', center: 'Căn giữa', justify: 'Căn đều' },
  lineHeight: { title: 'Giãn dòng', default: 'Mặc định' },
  link: {
    insert: 'Chèn liên kết',
    text: 'Văn bản liên kết',
    url: 'URL liên kết',
    unLink: 'Bỏ liên kết',
    edit: 'Sửa liên kết',
    view: 'Xem liên kết'
  },
  textStyle: {
    bold: 'In đậm',
    clear: 'Xóa định dạng',
    code: 'Mã trong dòng',
    italic: 'In nghiêng',
    sub: 'Chỉ số dưới',
    sup: 'Chỉ số trên',
    through: 'Gạch ngang',
    underline: 'Gạch dưới'
  },
  undo: { undo: 'Hoàn tác', redo: 'Làm lại' },
  todo: { todo: 'Việc cần làm' },
  listModule: { unOrderedList: 'Danh sách dấu đầu dòng', orderedList: 'Danh sách đánh số' },
  tableModule: {
    deleteCol: 'Xóa cột',
    deleteRow: 'Xóa hàng',
    deleteTable: 'Xóa bảng',
    widthAuto: 'Chiều rộng tự động',
    insertCol: 'Chèn cột',
    insertRow: 'Chèn hàng',
    insertTable: 'Chèn bảng',
    header: 'Hàng tiêu đề'
  },
  videoModule: {
    delete: 'Xóa',
    uploadVideo: 'Tải video lên',
    insertVideo: 'Chèn video',
    videoSrc: 'Nguồn video',
    videoSrcPlaceHolder: 'URL video hoặc mã iframe',
    videoPoster: 'Ảnh bìa video',
    videoPosterPlaceHolder: 'URL ảnh bìa',
    ok: 'Xác nhận',
    editSize: 'Sửa kích thước',
    width: 'Chiều rộng',
    height: 'Chiều cao'
  },
  uploadImgModule: { uploadImage: 'Tải ảnh lên', uploadError: 'Không tải được {{fileName}}' },
  highLightModule: { selectLang: 'Ngôn ngữ' }
})
