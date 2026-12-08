import type { UploadRawFile } from 'element-plus'

const message = useMessage() // 消息

enum UploadType {
  Image = 'image',
  Voice = 'voice',
  Video = 'video'
}

const useBeforeUpload = (type: UploadType, maxSizeMB: number) => {
  const fn = (rawFile: UploadRawFile): boolean => {
    let allowTypes: string[] = []
    let name = ''

    switch (type) {
      case UploadType.Image:
        allowTypes = ['image/jpeg', 'image/png', 'image/gif', 'image/bmp', 'image/jpg']
        maxSizeMB = 2
        name = 'Ảnh'
        break
      case UploadType.Voice:
        allowTypes = ['audio/mp3', 'audio/mpeg', 'audio/wma', 'audio/wav', 'audio/amr']
        maxSizeMB = 2
        name = 'Âm thanh'
        break
      case UploadType.Video:
        allowTypes = ['video/mp4']
        maxSizeMB = 10
        name = 'Video'
        break
    }
    // 格式不正确
    if (!allowTypes.includes(rawFile.type)) {
      message.error(`Tệp ${name} sai định dạng.`)
      return false
    }
    // 大小不正确
    if (rawFile.size / 1024 / 1024 > maxSizeMB) {
      message.error(`Tệp ${name} không được lớn hơn ${maxSizeMB} MB.`)
      return false
    }

    return true
  }

  return fn
}

export { UploadType, useBeforeUpload }
