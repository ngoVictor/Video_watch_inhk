mod assets;
mod cmg;
mod config;
mod constants;
mod live;
mod media;
mod playlist;
mod prefix;
mod sdk;
mod sign;
mod ticket;
mod ts_decrypt;
mod ts_remux;
mod flow;

use axum::{extract::{Path, State}, http::{HeaderMap, StatusCode, Uri}, response::{IntoResponse, Response}, routing::get, Router};
use jni::{JNIEnv, objects::{JClass, JString}, sys::{jint, jstring}};
use std::{collections::HashMap, sync::{Mutex, OnceLock}};

#[derive(Clone)]
struct Session { channel: config::Channel, media: media::MediaPipeline }
static SESSIONS: OnceLock<Mutex<HashMap<i32, tokio::sync::oneshot::Sender<()>>>> = OnceLock::new();

fn failure(error: anyhow::Error) -> Response {
    // Never export signatures, token-bearing URLs, response headers, or notice videos.
    let restricted = error.to_string().contains("iretcode=5");
    let text = if restricted { "region_restricted" } else { "provider_failed" };
    (if restricted {StatusCode::FORBIDDEN} else {StatusCode::BAD_GATEWAY}, text).into_response()
}
async fn playlist(State(state): State<Session>, headers: HeaderMap, uri: Uri) -> Response {
    match state.media.local_ts_playlist(&state.channel, &headers, &uri).await {
        Ok(text) => ([("content-type", "application/vnd.apple.mpegurl"), ("cache-control", "no-store")], text).into_response(),
        Err(error) => failure(error),
    }
}
async fn segment(State(state): State<Session>, Path((ch, file)): Path<(String, String)>) -> Response {
    if ch != state.channel.ch { return StatusCode::NOT_FOUND.into_response(); }
    let Some(id) = file.strip_suffix(".ts") else { return StatusCode::NOT_FOUND.into_response(); };
    match state.media.segment(&state.channel, id).await {
        Ok(body) => ([("content-type", "video/mp2t"), ("cache-control", "no-store")], body).into_response(),
        Err(error) => failure(error),
    }
}
fn open(json: &str) -> anyhow::Result<i32> {
    let channel: config::Channel = serde_json::from_str(json)?;
    anyhow::ensure!(channel.ch == "selected" && !channel.cnlid.is_empty() && !channel.livepid.is_empty(), "invalid channel");
    let listener = std::net::TcpListener::bind("127.0.0.1:0")?;
    listener.set_nonblocking(true)?;
    let port = listener.local_addr()?.port() as i32;
    let (stop, stopped) = tokio::sync::oneshot::channel();
    let runtime = tokio::runtime::Builder::new_multi_thread().worker_threads(2).enable_all().build()?;
    let live = live::LiveClient::new()?;
    let media = media::MediaPipeline::new(live)?;
    SESSIONS.get_or_init(|| Mutex::new(HashMap::new())).lock().unwrap().insert(port, stop);
    std::thread::spawn(move || {
        runtime.block_on(async move {
            if let Ok(listener) = tokio::net::TcpListener::from_std(listener) {
                let app = Router::new().route("/live/selected.m3u8", get(playlist))
                    .route("/segment/{ch}/{file}", get(segment)).with_state(Session {channel, media});
                tokio::select! { _ = async { let _ = axum::serve(listener, app).await; } => {}, _ = stopped => {} }
            }
        });
        SESSIONS.get().unwrap().lock().unwrap().remove(&port);
    });
    Ok(port)
}

#[no_mangle]
pub extern "system" fn Java_hk_jiakan_tv_playback_YangshipinPreparation_nativeOpen(mut env: JNIEnv, _: JClass, json: JString) -> jstring {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| -> anyhow::Result<i32> {
        let json: String = env.get_string(&json)?.into();
        open(&json)
    }));
    let text = match result { Ok(Ok(port)) => format!("{{\"port\":{port}}}"), _ => "{\"error\":\"native_start_failed\"}".into() };
    env.new_string(text).map(|v| v.into_raw()).unwrap_or(std::ptr::null_mut())
}
#[no_mangle]
pub extern "system" fn Java_hk_jiakan_tv_playback_YangshipinPreparation_nativeClose(_: JNIEnv, _: JClass, port: jint) {
    if let Some(sessions) = SESSIONS.get() { if let Some(stop) = sessions.lock().unwrap().remove(&port) { let _ = stop.send(()); } }
}
