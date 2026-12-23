# 「我的四六级」邮箱登录云同步 — Supabase 配置指引

云同步用免费的 Supabase 项目：Auth 管邮箱密码登录，Postgres 一张表存每人的进度 JSON，
行级权限（RLS）保证只能读写自己的数据。配置一次即可，之后重装/换机登录邮箱就恢复。

## 你要做的（约 5 分钟）

1. 打开 https://supabase.com ，用 GitHub 或邮箱注册（免费版够用）。
2. 点 **New project** 新建项目：名字随便（如 `cet-vocab`），数据库密码自己设一个记好
   （这个密码不用发给任何人），区域选离中国近的（如 Singapore / Tokyo），等项目建好。
3. 左侧进 **SQL Editor**，把下面整段 SQL 粘进去，点 **Run**：

```sql
create table if not exists public.user_progress (
  user_id uuid primary key references auth.users (id) on delete cascade,
  data jsonb not null,
  updated_at timestamptz not null default now()
);

alter table public.user_progress enable row level security;

create policy "own row select" on public.user_progress
  for select using (auth.uid() = user_id);
create policy "own row insert" on public.user_progress
  for insert with check (auth.uid() = user_id);
create policy "own row update" on public.user_progress
  for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
```

4. 左侧进 **Authentication → Sign In / Providers → Email**，确认 Email 登录开启。
   想注册后不用查邮件确认，可把 **Confirm email** 关掉（自己用更方便；开着也行，
   注册后点邮件里的确认链接再登录）。
5. 左侧进 **Project Settings → API**（或顶部的 Connect），复制两样发给宫司：
   - **Project URL**（形如 `https://xxxx.supabase.co`）
   - **anon public** key（一长串，标着 anon / public 的那个；
     **不要**发 service_role key，那个是管理员密钥，绝不能进 app）

anon key 本身是公开客户端密钥，受上面 RLS 保护：拿着它也只能读写自己登录账号的那一行，
所以可以注入 app。你的登录密码只在 app 里输入、只发给 Supabase，不经聊天。

## 宫司拿到 URL + anon key 后

把源码占位符 `__SUPABASE_URL__` / `__SUPABASE_ANON_KEY__`（Core.kt）替换为真值打包，
与 ntfy 频道名同一注入流程；仓库源码仍只留占位符。注入后 app 设置页
「账号与云同步」即可注册/登录，登录后自动拉云端只增合并并上传本地进度，
之后启动自动同步，也可手动「立即同步」。

## 同步规则

- 同步内容：已学/生疏/打卡火苗/设置/短文记录（整份进度 JSON 一行）。
- 只增合并：本地与云端逐词取并集、计数取较大，绝不覆盖丢失；重复同步幂等。
- 离线本地优先：没网照常背，联网后（启动/手动/登录时）同步。
- 退出登录只清本机令牌，本地与云端数据都保留。
