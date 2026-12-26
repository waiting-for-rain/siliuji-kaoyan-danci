// syncPull —— 我的四六级云同步拉取（腾讯云开发 CloudBase 普通事件云函数）
// 客户端协议：POST https://<环境ID>.api.tcloudbasegateway.com/v1/functions/syncPull
//   请求头 Authorization: Bearer <登录 access_token>，body {}（event 为空对象）
//   返回 JSON {updatedAt, data}；无记录返回 {updatedAt:0, data:null}
// 身份只认登录态 uid，不接受客户端传入的 uid；只读本人那一行（文档 _id = uid）。
const cloudbase = require('@cloudbase/node-sdk');

const app = cloudbase.init({ env: cloudbase.SYMBOL_CURRENT_ENV });
const db = app.database();

exports.main = async (event, context) => {
  const { uid } = await app.auth().getUserInfo();
  if (!uid) {
    // 抛错让网关返回非 2xx，客户端据此判定同步失败并入本地队列重试，
    // 不要返回 200 的错误 JSON（客户端会误判成功）。
    throw new Error('unauthorized: no login uid');
  }
  const res = await db.collection('user_progress').doc(uid).get();
  const row = res && res.data && res.data[0];
  if (!row) return { updatedAt: 0, data: null };
  return {
    updatedAt: typeof row.updatedAt === 'number' ? row.updatedAt : 0,
    data: row.data || null,
  };
};
