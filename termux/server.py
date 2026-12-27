import base64
import email.parser
import glob
import http.server
import json
import os
import platform
import shutil
import subprocess
import tempfile
import zipfile


def is_termux():
    prefix = os.environ.get('PREFIX', '')
    home = os.environ.get('HOME', '')
    return (
        'com.termux' in prefix
        or 'com.termux' in home
        or os.path.exists('/data/data/com.termux/files/usr')
    )


def detect_sdk_root():
    home = os.environ.get('HOME', '')
    prefix = os.environ.get('PREFIX', '')
    candidates = [
        os.environ.get('ANDROID_SDK_ROOT', ''),
        os.environ.get('ANDROID_HOME', ''),
        os.path.join(home, 'android-sdk') if home else '',
        os.path.join(home, 'Android', 'Sdk') if home else '',
        os.path.join(prefix, 'opt', 'android-sdk') if prefix else '',
    ]
    for candidate in candidates:
        if candidate and os.path.isdir(candidate):
            return candidate
    return ''


def detect_aapt2(sdk_root):
    prefix = os.environ.get('PREFIX', '')
    candidates = [
        os.environ.get('TERMUX_AAPT2_PATH', ''),
        shutil.which('aapt2') or '',
        os.path.join(prefix, 'bin', 'aapt2') if prefix else '',
        os.path.join(prefix, 'bin', 'arm-aapt2') if prefix else '',
    ]
    if sdk_root:
        candidates.extend(
            sorted(glob.glob(os.path.join(sdk_root, 'build-tools', '*', 'aapt2')), reverse=True)
        )
    for candidate in candidates:
        if candidate and os.path.isfile(candidate) and os.access(candidate, os.X_OK):
            return candidate
    return ''


def detect_java_version():
    try:
        res = subprocess.run(['java', '-version'], capture_output=True, text=True, timeout=5)
        out = (res.stderr or res.stdout).strip().splitlines()
        return out[0] if out else ''
    except Exception:
        return ''


def extract_project_zip(headers, body):
    raw = (
        b'Content-Type: '
        + headers.get('Content-Type', '').encode()
        + b'\r\nMIME-Version: 1.0\r\n\r\n'
        + body
    )
    msg = email.parser.BytesParser().parsebytes(raw)
    for part in msg.walk():
        if (
            part.get_content_disposition() == 'form-data'
            and part.get_param('name', header='content-disposition') == 'project'
        ):
            return part.get_payload(decode=True)
    raise ValueError('Missing multipart field: project')


def safe_extract_zip(zpath, dest):
    dest_abs = os.path.abspath(dest)
    with zipfile.ZipFile(zpath) as zf:
        for member in zf.infolist():
            target = os.path.abspath(os.path.join(dest_abs, member.filename))
            if not target.startswith(dest_abs + os.sep) and target != dest_abs:
                raise ValueError(f'Unsafe zip path: {member.filename}')
        zf.extractall(dest_abs)


def build_gradle_command(project_dir, sdk_root, aapt2_path):
    gradlew = os.path.join(project_dir, 'gradlew')
    wrapper_jar = os.path.join(project_dir, 'gradle', 'wrapper', 'gradle-wrapper.jar')
    system_gradle = shutil.which('gradle')
    if os.path.isfile(gradlew) and os.path.isfile(wrapper_jar):
        os.chmod(gradlew, 0o755)
        cmd = [gradlew]
    elif system_gradle:
        cmd = [system_gradle]
    elif os.path.isfile(gradlew):
        os.chmod(gradlew, 0o755)
        cmd = [gradlew]
    else:
        return None
    cmd.extend(['assembleDebug', '--no-daemon', '--console=plain'])
    arch = platform.machine().lower()
    if is_termux() or 'aarch64' in arch or 'arm' in arch:
        xmx = os.environ.get('TERMUX_GRADLE_XMX', '1536m')
        workers = os.environ.get('TERMUX_GRADLE_WORKERS', '2')
        cmd.extend([
            f'-Dorg.gradle.jvmargs=-Xmx{xmx} -Dfile.encoding=UTF-8',
            f'--max-workers={workers}',
        ])
        if aapt2_path:
            cmd.append(f'-Pandroid.aapt2FromMavenOverride={aapt2_path}')
    return cmd


class BuildHandler(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path in ('/health', '/'):
            sdk_root = detect_sdk_root()
            aapt2_path = detect_aapt2(sdk_root)
            payload = json.dumps({
                'ok': True,
                'termux': is_termux(),
                'arch': platform.machine(),
                'gradle': shutil.which('gradle') or '',
                'aapt2': aapt2_path,
                'android_sdk_root': sdk_root,
                'java': detect_java_version(),
            }).encode()
            self.send_response(200)
            self.send_header('Content-Type', 'application/json')
            self.send_header('Content-Length', str(len(payload)))
            self.end_headers()
            self.wfile.write(payload)
            return
        self.send_response(404)
        self.end_headers()

    def do_POST(self):
        accept = self.headers.get('Accept', '')
        stream = 'ndjson' in accept or self.headers.get('X-Stream-Gradle-Logs') == 'true'
        length = int(self.headers.get('Content-Length', 0))
        zip_bytes = extract_project_zip(self.headers, self.rfile.read(length))
        sdk_root = detect_sdk_root()
        aapt2_path = detect_aapt2(sdk_root)
        env = os.environ.copy()
        if sdk_root:
            env['ANDROID_SDK_ROOT'] = sdk_root
            env['ANDROID_HOME'] = sdk_root
        with tempfile.TemporaryDirectory() as tmp:
            zpath = os.path.join(tmp, 'project.zip')
            with open(zpath, 'wb') as f:
                f.write(zip_bytes)
            safe_extract_zip(zpath, tmp)
            cmd = build_gradle_command(tmp, sdk_root, aapt2_path)
            if not cmd:
                self.send_response(500)
                self.end_headers()
                self.wfile.write(b'Neither gradlew nor global gradle found on PATH')
                return
            host_tag = 'Termux' if is_termux() else platform.system()
            banner = f'> Host: {host_tag} ({platform.machine()}) | SDK: {sdk_root or "env"} | aapt2: {aapt2_path or "maven-default"}'
            if stream:
                self.send_response(200)
                self.send_header('Content-Type', 'application/x-ndjson')
                self.end_headers()
                self.wfile.write((json.dumps({'type': 'log', 'line': banner}) + '\n').encode())
                if is_termux() and not aapt2_path:
                    self.wfile.write((json.dumps({
                        'type': 'log',
                        'level': 'warn',
                        'line': 'Warning: ARM64 aapt2 not found. Run: pkg install aapt2'
                    }) + '\n').encode())
                self.wfile.flush()
                proc = subprocess.Popen(
                    cmd, cwd=tmp, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True
                )
                for line in proc.stdout:
                    self.wfile.write((json.dumps({'type': 'log', 'line': line.rstrip()}) + '\n').encode())
                    self.wfile.flush()
                rc = proc.wait()
                apks = glob.glob(os.path.join(tmp, 'app/build/outputs/apk/debug/*.apk'))
                if rc != 0 or not apks:
                    self.wfile.write((json.dumps({'type': 'error', 'message': 'Gradle build failed'}) + '\n').encode())
                else:
                    with open(apks[0], 'rb') as apk_file:
                        b64 = base64.b64encode(apk_file.read()).decode()
                    self.wfile.write((json.dumps({'type': 'apk', 'base64': b64}) + '\n').encode())
                self.wfile.flush()
                return
            res = subprocess.run(cmd, cwd=tmp, env=env, capture_output=True, text=True)
            apks = glob.glob(os.path.join(tmp, 'app/build/outputs/apk/debug/*.apk'))
            if res.returncode != 0 or not apks:
                self.send_response(500)
                self.end_headers()
                self.wfile.write((res.stderr or res.stdout).encode())
                return
            with open(apks[0], 'rb') as apk_file:
                apk_data = apk_file.read()
            self.send_response(200)
            self.send_header('Content-Type', 'application/vnd.android.package-archive')
            self.send_header('Content-Length', str(len(apk_data)))
            self.end_headers()
            self.wfile.write(apk_data)


if __name__ == '__main__':
    port = int(os.environ.get('PORT', os.environ.get('TERMUX_BUILD_PORT', '8080')))
    print(f'Ai ApkBuild Termux/Local Server listening on http://127.0.0.1:{port}/build')
    http.server.ThreadingHTTPServer(('0.0.0.0', port), BuildHandler).serve_forever()
