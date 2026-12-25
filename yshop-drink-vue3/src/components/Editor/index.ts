import Editor from './src/Editor.vue'
import { IDomEditor } from '@wangeditor/editor'

export interface EditorExpose {
  getEditorRef: () => Promise<IDomEditor>
}

/** wangEditor trả về '<p><br></p>' khi chưa có nội dung, không phải chuỗi rỗng */
export const isEditorEmpty = (html?: string | null) =>
  !html ||
  (!/<(img|video|audio|iframe|embed|object|hr)\b/i.test(html) &&
    !html.replace(/<[^>]*>|&nbsp;|\s/g, ''))

export { Editor }
