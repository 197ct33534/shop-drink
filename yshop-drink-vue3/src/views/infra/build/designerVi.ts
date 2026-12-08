const disabled = 'Vô hiệu hóa'
const placeholder = 'Văn bản gợi ý'
const clearable = 'Cho phép xóa giá trị'
const size = 'Kích thước'
const type = 'Kiểu'
const width = 'Chiều rộng'
const height = 'Chiều cao'
const min = 'Giá trị nhỏ nhất'
const max = 'Giá trị lớn nhất'
const step = 'Bước nhảy'
const readonly = 'Chỉ đọc'
const editable = 'Cho phép nhập trực tiếp'
const align = 'Căn lề'
const prefixIcon = 'Biểu tượng đầu ô'
const clearIcon = 'Biểu tượng xóa giá trị'
const pickerOptions = 'Tùy chọn của bộ chọn'
const startPlaceholder = 'Văn bản gợi ý cho mốc bắt đầu'
const endPlaceholder = 'Văn bản gợi ý cho mốc kết thúc'

export default {
  name: 'vi',
  form: {
    field: 'Tên trường',
    title: 'Tiêu đề',
    info: 'Mô tả',
    control: 'Điều kiện hiển thị',
    clear: 'Xóa',
    refresh: 'Làm mới',
    labelPosition: 'Vị trí nhãn',
    size,
    labelWidth: 'Chiều rộng nhãn',
    hideRequiredAsterisk: 'Ẩn dấu sao ở trường bắt buộc',
    showMessage: 'Hiện thông báo lỗi kiểm tra',
    inlineMessage: 'Hiện thông báo lỗi ngay trong dòng',
    submitBtn: 'Hiện nút gửi biểu mẫu',
    resetBtn: 'Hiện nút đặt lại biểu mẫu',
    submit: 'Gửi',
    reset: 'Đặt lại'
  },
  validate: {
    type: 'Kiểu giá trị',
    typePlaceholder: 'Chọn kiểu giá trị',
    trigger: 'Thời điểm kiểm tra',
    mode: 'Cách kiểm tra',
    modes: {
      required: 'Bắt buộc',
      pattern: 'Biểu thức chính quy',
      min,
      max,
      len: 'Độ dài'
    },
    message: 'Thông báo lỗi',
    auto: 'Tạo tự động',
    autoRequired: 'Vui lòng nhập {title}',
    autoMode: 'Vui lòng nhập đúng {title}',
    requiredPlaceholder: 'Nhập thông báo'
  },
  tableOptions: { handle: 'Xóa', add: 'Thêm' },
  struct: {
    title: 'Sửa dữ liệu',
    submit: 'Xác nhận',
    cancel: 'Hủy',
    error: 'Dữ liệu nhập sai định dạng'
  },
  fetch: {
    action: 'URL yêu cầu',
    actionRequired: 'Nhập URL yêu cầu',
    method: 'Phương thức',
    dataType: 'Kiểu dữ liệu',
    data: 'Dữ liệu gửi kèm',
    headers: 'Tiêu đề HTTP',
    parse: 'Hàm phân tích dữ liệu',
    parseInfo: 'Trả về cấu trúc dữ liệu mà thành phần yêu cầu',
    parseValidate: 'Nhập hàm phân tích hợp lệ'
  },
  designer: {
    preview: 'Xem trước',
    clear: 'Xóa tất cả',
    clearConfirm: 'Xóa',
    clearCancel: 'Hủy',
    clearConfirmTitle: 'Xóa toàn bộ nội dung thiết kế hiện tại?',
    config: {
      component: 'Thành phần',
      form: 'Biểu mẫu',
      rule: 'Thông tin chung',
      props: 'Thuộc tính',
      validate: 'Kiểm tra dữ liệu'
    }
  },
  menu: { main: 'Biểu mẫu', aide: 'Thành phần phụ', layout: 'Bố cục' },
  props: {
    required: 'Bắt buộc',
    options: 'Dữ liệu tùy chọn',
    option: 'Tùy chọn',
    optionsType: { json: 'JSON', fetch: 'Lấy qua API', struct: 'Cấu trúc' }
  },
  components: {
    group: {
      name: 'Biểu mẫu con',
      props: {
        disabled,
        syncDisabled: 'Đồng bộ trạng thái vô hiệu hóa với biểu mẫu con',
        expand: 'Mở rộng mặc định',
        button: 'Hiện nút thao tác',
        sortBtn: 'Hiện nút sắp xếp',
        min: 'Số mục tối thiểu',
        max: 'Số mục tối đa',
        mode: 'Chế độ',
        modeOpts: { subform: 'Biểu mẫu con', group: 'Nhóm' }
      }
    },
    radio: {
      name: 'Chọn một',
      props: { disabled, type: 'Dạng nút', textColor: 'Màu chữ khi chọn', fill: 'Màu nền và viền khi chọn' }
    },
    checkbox: {
      name: 'Chọn nhiều',
      props: {
        disabled, type: 'Dạng nút', min: 'Số lựa chọn tối thiểu', max: 'Số lựa chọn tối đa',
        textColor: 'Màu chữ khi chọn', fill: 'Màu nền và viền khi chọn'
      }
    },
    input: {
      name: 'Ô nhập văn bản',
      props: {
        type, maxlength: 'Độ dài tối đa', minlength: 'Độ dài tối thiểu',
        showWordLimit: 'Hiện số ký tự đã nhập', placeholder, clearable,
        showPassword: 'Cho phép hiện hoặc ẩn mật khẩu', disabled, prefixIcon, suffixIcon: 'Biểu tượng cuối ô',
        rowsInfo: 'Chỉ áp dụng cho vùng nhập nhiều dòng', rows: 'Số dòng',
        autocomplete: 'Tự động điền', readonly, resize: 'Cho phép đổi kích thước',
        autofocus: 'Tự động đặt con trỏ'
      }
    },
    inputNumber: {
      name: 'Ô nhập số',
      props: {
        min, max, step, stepStrictly: 'Chỉ cho nhập bội số của bước nhảy', disabled,
        controls: 'Hiện nút tăng giảm', controlsPosition: 'Vị trí nút tăng giảm', placeholder
      }
    },
    select: {
      name: 'Danh sách thả xuống',
      props: {
        multiple: 'Cho phép chọn nhiều', disabled, clearable, collapseTags: 'Thu gọn các mục đã chọn',
        multipleLimit: 'Số mục tối đa có thể chọn. Nhập 0 để bỏ giới hạn',
        autocomplete: 'Tự động điền', placeholder, filterable: 'Cho phép tìm kiếm',
        allowCreate: 'Cho phép tạo mục mới', noMatchText: 'Thông báo khi không có kết quả phù hợp',
        noDataText: 'Thông báo khi danh sách rỗng', reserveKeyword: 'Giữ từ khóa sau khi chọn',
        defaultFirstOption: 'Nhấn Enter để chọn kết quả đầu tiên',
        popperAppendToBody: 'Gắn danh sách vào phần tử body',
        automaticDropdown: 'Tự mở danh sách khi vào ô chọn'
      }
    },
    switch: {
      name: 'Công tắc',
      props: {
        disabled, width, activeText: 'Nhãn khi bật', inactiveText: 'Nhãn khi tắt',
        activeValue: 'Giá trị khi bật', inactiveValue: 'Giá trị khi tắt',
        activeColor: 'Màu nền khi bật', inactiveColor: 'Màu nền khi tắt'
      }
    },
    slider: {
      name: 'Thanh trượt',
      props: {
        min, max, disabled, step, showInput: 'Hiện ô nhập cho chế độ một giá trị',
        showInputControls: 'Hiện nút điều chỉnh ô nhập', showStops: 'Hiện vạch chia',
        range: 'Chọn khoảng', vertical: 'Chế độ dọc', height: 'Chiều cao ở chế độ dọc'
      }
    },
    timePicker: {
      name: 'Chọn giờ',
      props: {
        pickerOptions, readonly, disabled, editable, clearable, placeholder, startPlaceholder,
        endPlaceholder, isRange: 'Chọn khoảng giờ', arrowControl: 'Điều chỉnh bằng mũi tên',
        align, prefixIcon, clearIcon
      }
    },
    datePicker: {
      name: 'Chọn ngày',
      props: {
        pickerOptions, readonly, disabled, type, editable, clearable, placeholder,
        startPlaceholder, endPlaceholder, format: 'Định dạng hiển thị', align,
        rangeSeparator: 'Dấu phân cách khoảng', unlinkPanels: 'Cho phép hai lịch chuyển tháng độc lập',
        prefixIcon, clearIcon
      }
    },
    rate: {
      name: 'Đánh giá',
      props: {
        max: 'Điểm tối đa', disabled: readonly, allowHalf: 'Cho phép chấm nửa điểm',
        voidColor: 'Màu biểu tượng chưa chọn', disabledVoidColor: 'Màu biểu tượng chưa chọn khi chỉ đọc',
        voidIconClass: 'Lớp CSS của biểu tượng chưa chọn',
        disabledVoidIconClass: 'Lớp CSS của biểu tượng chưa chọn khi chỉ đọc',
        showScore: 'Hiện số điểm', textColor: 'Màu chữ', scoreTemplate: 'Mẫu hiển thị điểm'
      }
    },
    colorPicker: {
      name: 'Chọn màu',
      props: { disabled, showAlpha: 'Cho phép chọn độ trong suốt', colorFormat: 'Định dạng màu' }
    },
    row: {
      name: 'Bố cục lưới',
      props: { gutter: 'Khoảng cách giữa các cột', type: 'Kiểu bố cục Flex', justify: 'Căn ngang', align: 'Căn dọc' }
    },
    col: {
      name: 'Cột lưới',
      props: { span: 'Số ô chiếm chỗ', offset: 'Số ô lùi từ trái', push: 'Số ô dịch sang phải', pull: 'Số ô dịch sang trái' }
    },
    tab: {
      name: 'Nhóm thẻ',
      props: { type: 'Kiểu hiển thị', closable: 'Cho phép đóng thẻ', tabPosition: 'Vị trí thẻ', stretch: 'Dàn đều chiều rộng thẻ' }
    },
    'tab-pane': {
      name: 'Thẻ',
      props: { label: 'Tiêu đề thẻ', disabled, name: 'Mã thẻ', lazy: 'Chỉ hiển thị nội dung khi mở' }
    },
    'el-divider': {
      name: 'Đường phân cách',
      props: { direction: 'Hướng đường phân cách', formCreateChild: 'Văn bản trên đường phân cách', contentPosition: 'Vị trí văn bản' }
    },
    cascader: {
      name: 'Chọn phân cấp',
      props: {
        props: 'Tùy chọn cấu hình', size, placeholder, disabled, clearable,
        showAllLevels: 'Hiện đầy đủ các cấp đã chọn', collapseTags: 'Thu gọn các mục đã chọn',
        separator: 'Dấu phân cách'
      }
    },
    upload: {
      name: 'Tải tệp lên',
      props: {
        uploadType: 'Kiểu tải lên', action: 'URL tải lên (bắt buộc)', headers: 'Tiêu đề HTTP',
        multiple: 'Cho phép chọn nhiều tệp', data: 'Tham số gửi kèm', name: 'Tên trường tệp',
        withCredentials: 'Gửi kèm cookie xác thực', accept: 'Loại tệp được phép',
        autoUpload: 'Tải ngay khi chọn tệp', disabled, limit: 'Số tệp tối đa'
      }
    },
    'el-transfer': {
      name: 'Danh sách chuyển mục',
      props: {
        data: 'Nguồn dữ liệu', filterable: 'Cho phép tìm kiếm', filterPlaceholder: 'Gợi ý tìm kiếm',
        targetOrder: 'Thứ tự danh sách bên phải', titles: 'Tiêu đề danh sách',
        buttonTexts: 'Nhãn nút', format: 'Mẫu hiển thị số mục đã chọn',
        props: 'Bí danh trường dữ liệu', leftDefaultChecked: 'Các mã chọn mặc định bên trái',
        rightDefaultChecked: 'Các mã chọn mặc định bên phải'
      }
    },
    tree: {
      name: 'Cây phân cấp',
      props: {
        emptyText: 'Thông báo khi cây rỗng', props: 'Tùy chọn cấu hình',
        renderAfterExpand: 'Chỉ hiển thị nút con sau khi mở nút cha',
        defaultExpandAll: 'Mở tất cả nút mặc định', expandOnClickNode: 'Mở rộng khi bấm nút',
        checkOnClickNode: 'Đánh dấu khi bấm nút', autoExpandParent: 'Tự mở nút cha',
        checkStrictly: 'Đánh dấu nút cha và nút con độc lập',
        accordion: 'Chỉ mở một nút cùng cấp', indent: 'Thụt lề giữa các cấp (px)',
        iconClass: 'Lớp CSS của biểu tượng', nodeKey: 'Trường định danh duy nhất của nút'
      }
    },
    'el-alert': {
      name: 'Cảnh báo',
      description: 'Mô tả',
      props: {
        title: 'Tiêu đề', type: 'Loại cảnh báo', description: 'Văn bản phụ',
        closable: 'Cho phép đóng', center: 'Căn giữa', closeText: 'Nhãn nút đóng',
        showIcon: 'Hiện biểu tượng', effect: 'Kiểu màu'
      }
    },
    span: { name: 'Văn bản', props: { formCreateTitle: 'Tiêu đề', formCreateChild: 'Nội dung' } },
    div: { name: 'Khoảng trống', props: { height } },
    'el-button': {
      name: 'Nút',
      props: {
        formCreateChild: 'Nội dung', size, type, plain: 'Dạng viền', round: 'Bo góc',
        circle: 'Dạng tròn', loading: 'Hiện đang tải', disabled, icon: 'Lớp CSS của biểu tượng'
      }
    },
    'fc-editor': { name: 'Trình soạn thảo', props: { disabled } }
  }
}
