export const names = ['', '小林', '小周', '小陈']
export const categories = ['全部分类', '数码产品', '生活用品', '书籍文具', '衣物配饰', '其他']
export const locations = ['', '图书馆', '第一食堂', '教学楼', '体育馆', '宿舍区', '其他']
export const states = { OPEN: '寻找中', PENDING: '待审核', APPROVED: '待归还', RETURNED: '已归还' }

export function actions(item, actor, claim) {
  if (item.kind !== 'FOUND') return []
  if (actor !== item.ownerId) return item.status === 'OPEN' ? ['APPLY'] : []
  if (!claim || item.status !== claim.status) return []
  if (item.status === 'PENDING') return ['APPROVE', 'REJECT']
  return item.status === 'APPROVED' ? ['RETURN'] : []
}
