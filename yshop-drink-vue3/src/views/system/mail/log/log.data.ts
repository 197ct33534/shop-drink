import type { CrudSchema } from '@/hooks/web/useCrudSchemas'
import { dateFormatter } from '@/utils/formatTime'
import * as MailAccountApi from '@/api/system/mail/account'

// 邮箱账号的列表
const accountList = await MailAccountApi.getSimpleMailAccountList()

const crudSchemas = reactive<CrudSchema[]>([
  {
    label: 'Mã',
    field: 'id'
  },
  {
    label: 'Thời điểm gửi',
    field: 'sendTime',
    formatter: dateFormatter,
    search: {
      show: true,
      component: 'DatePicker',
      componentProps: {
        valueFormat: 'YYYY-MM-DD HH:mm:ss',
        type: 'daterange',
        defaultTime: [new Date('1 00:00:00'), new Date('1 23:59:59')]
      }
    },
    detail: {
      dateFormat: 'YYYY-MM-DD HH:mm:ss'
    }
  },
  {
    label: 'Email nhận',
    field: 'toMail'
  },
  {
    label: 'Mã người dùng',
    field: 'userId',
    isSearch: true,
    isTable: false
  },
  {
    label: 'Loại người dùng',
    field: 'userType',
    dictType: DICT_TYPE.USER_TYPE,
    dictClass: 'number',
    isSearch: true,
    isTable: false
  },
  {
    label: 'Tiêu đề email',
    field: 'templateTitle'
  },
  {
    label: 'Nội dung email',
    field: 'templateContent',
    isTable: false
  },
  {
    label: 'Tham số email',
    field: 'templateParams',
    isTable: false
  },
  {
    label: 'Trạng thái gửi',
    field: 'sendStatus',
    dictType: DICT_TYPE.SYSTEM_MAIL_SEND_STATUS,
    dictClass: 'string',
    isSearch: true
  },
  {
    label: 'Tài khoản email',
    field: 'accountId',
    isTable: false,
    search: {
      show: true,
      component: 'Select',
      api: () => accountList,
      componentProps: {
        optionsAlias: {
          labelField: 'mail',
          valueField: 'id'
        }
      }
    }
  },
  {
    label: 'Email người gửi',
    field: 'fromMail',
    table: {
      label: 'Tài khoản email'
    }
  },
  {
    label: 'Mã mẫu',
    field: 'templateId',
    isSearch: true
  },
  {
    label: 'Mã mẫu',
    field: 'templateCode',
    isTable: false
  },
  {
    label: 'Tên người gửi',
    field: 'templateNickname',
    isTable: false
  },
  {
    label: 'Mã thông điệp trả về',
    field: 'sendMessageId',
    isTable: false
  },
  {
    label: 'Lỗi gửi',
    field: 'sendException',
    isTable: false
  },
  {
    label: 'Ngày tạo',
    field: 'createTime',
    isTable: false,
    formatter: dateFormatter,
    detail: {
      dateFormat: 'YYYY-MM-DD HH:mm:ss'
    }
  },
  {
    label: 'Thao tác',
    field: 'action',
    isDetail: false
  }
])
export const { allSchemas } = useCrudSchemas(crudSchemas)
