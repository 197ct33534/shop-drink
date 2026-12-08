const selectRule = [
  {
    type: 'select',
    field: 'selectType',
    title: 'Kiểu ô chọn',
    value: 'select',
    options: [
      { label: 'Danh sách thả xuống', value: 'select' },
      { label: 'Chọn một', value: 'radio' },
      { label: 'Chọn nhiều', value: 'checkbox' }
    ],
    // 参考 https://www.form-create.com/v3/guide/control 组件联动，单选框和多选框不需要多选属性
    control: [
      {
        value: 'select',
        condition: '=',
        method: 'hidden',
        rule: ['multiple']
      }
    ]
  },
  { type: 'switch', field: 'multiple', title: 'Cho phép chọn nhiều' },
  {
    type: 'switch',
    field: 'disabled',
    title: 'Vô hiệu hóa'
  },
  { type: 'switch', field: 'clearable', title: 'Cho phép xóa giá trị' },
  {
    type: 'switch',
    field: 'collapseTags',
    title: 'Thu gọn các mục đã chọn'
  },
  {
    type: 'inputNumber',
    field: 'multipleLimit',
    title: 'Số mục tối đa có thể chọn. Nhập 0 để bỏ giới hạn',
    props: { min: 0 }
  },
  {
    type: 'input',
    field: 'autocomplete',
    title: 'Tự động điền'
  },
  { type: 'input', field: 'placeholder', title: 'Văn bản gợi ý' },
  {
    type: 'switch',
    field: 'filterable',
    title: 'Cho phép tìm kiếm'
  },
  { type: 'switch', field: 'allowCreate', title: 'Cho phép tạo mục mới' },
  {
    type: 'input',
    field: 'noMatchText',
    title: 'Thông báo không có kết quả phù hợp'
  },
  {
    type: 'switch',
    field: 'remote',
    title: 'Tải tùy chọn từ máy chủ'
  },
  {
    type: 'Struct',
    field: 'remoteMethod',
    title: 'Hàm tìm kiếm từ xa'
  },
  { type: 'input', field: 'noDataText', title: 'Thông báo khi danh sách rỗng' },
  {
    type: 'switch',
    field: 'reserveKeyword',
    title: 'Giữ từ khóa sau khi chọn'
  },
  {
    type: 'switch',
    field: 'defaultFirstOption',
    title: 'Nhấn Enter để chọn kết quả đầu tiên'
  },
  {
    type: 'switch',
    field: 'popperAppendToBody',
    title: 'Gắn danh sách vào phần tử body',
    value: true
  },
  {
    type: 'switch',
    field: 'automaticDropdown',
    title: 'Tự mở danh sách khi vào ô chọn không có tìm kiếm'
  }
]

const apiSelectRule = [
  {
    type: 'input',
    field: 'url',
    title: 'URL',
    props: {
      placeholder: '/system/user/simple-list'
    }
  },
  {
    type: 'select',
    field: 'method',
    title: 'Phương thức yêu cầu',
    value: 'GET',
    options: [
      { label: 'GET', value: 'GET' },
      { label: 'POST', value: 'POST' }
    ],
    control: [
      {
        value: 'GET',
        condition: '!=',
        method: 'hidden',
        rule: [
          {
            type: 'input',
            field: 'data',
            title: 'Tham số yêu cầu dạng JSON',
            props: {
              autosize: true,
              type: 'textarea',
              placeholder: '{"type": 1}'
            }
          }
        ]
      }
    ]
  },
  {
    type: 'input',
    field: 'labelField',
    title: 'Trường nhãn',
    props: {
      placeholder: 'nickname'
    }
  },
  {
    type: 'input',
    field: 'valueField',
    title: 'Trường giá trị',
    props: {
      placeholder: 'id'
    }
  }
]

export { selectRule, apiSelectRule }
