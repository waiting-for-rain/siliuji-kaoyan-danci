// syncPush —— 我的四六级云同步上传（腾讯云开发 CloudBase 普通事件云函数）
// 客户端协议：POST https://<环境ID>.api.tcloudbasegateway.com/v1/functions/syncPush
//   请求头 Authorization: Bearer <登录 access_token>
//   body {updatedAt: <毫秒时间戳>, data: <学习状态备份 JSON>}，即 event 同形
//   返回 JSON {ok:true, updatedAt}
// 身份只认登录态 uid，不接受客户端传入的 uid；按 _id = uid upsert 本人那一行。
const cloudbase = require('@cloudbase/node-sdk');

const app = cloudbase.init({ env: cloudbase.SYMBOL_CURRENT_ENV });
const db = app.database();

exports.main = async (event, context) => {
  const { uid } = await app.auth().getUserInfo();
  if (!uid) {
    // 抛错让网关返回非 2xx，客户端据此判定上传失败并入本地队列重试，
    // 不要返回 200 的错误 JSON（客户端会误判成功）。
    throw new Error('unauthorized: no login uid');
  }
  const body = typeof event === 'string' ? JSON.parse(event) : (event || {});
  const updatedAt = typeof body.updatedAt === 'number' ? body.updatedAt : Date.now();
  const data = body.data;
  if (!data || typeof data !== 'object' || data.app !== 'my-cet-vocab') {
    throw new Error('invalid payload: data.app must be my-cet-vocab');
  }
  await db.collection('user_progress').doc(uid).set({
    uid,
    updatedAt,
    data,
    serverUpdatedAt: Date.now(),
  });
  return { ok: true, updatedAt };
};
