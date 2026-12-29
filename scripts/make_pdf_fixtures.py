"""Writes the PDF fixtures used by the instrumented tests.

Run from the repository root: python3 scripts/make_pdf_fixtures.py
Outputs go to app/src/androidTest/assets/pdf/. The files are committed; this script shows how they were made.
  corrupt.pdf     starts like a PDF but has no objects, no xref and no trailer
  password.pdf    one blank page, encrypted with RC4 40-bit, user password "secret"
  pages200.pdf    200 A4 pages, each with a coloured rectangle and rules, no fonts
"""
import hashlib
import os

OUT = os.path.join("app", "src", "androidTest", "assets", "pdf")
PAD = bytes([0x28, 0xBF, 0x4E, 0x5E, 0x4E, 0x75, 0x8A, 0x41, 0x64, 0x00, 0x4E, 0x56, 0xFF, 0xFA, 0x01, 0x08,
             0x2E, 0x2E, 0x00, 0xB6, 0xD0, 0x68, 0x3E, 0x80, 0x2F, 0x0C, 0xA9, 0xFE, 0x64, 0x53, 0x69, 0x7A])


def rc4(key: bytes, data: bytes) -> bytes:
    s = list(range(256))
    j = 0
    for i in range(256):
        j = (j + s[i] + key[i % len(key)]) % 256
        s[i], s[j] = s[j], s[i]
    out = bytearray()
    i = j = 0
    for byte in data:
        i = (i + 1) % 256
        j = (j + s[i]) % 256
        s[i], s[j] = s[j], s[i]
        out.append(byte ^ s[(s[i] + s[j]) % 256])
    return bytes(out)


def pad(password: bytes) -> bytes:
    return (password + PAD)[:32]


def write_pdf(path: str, objects: list, trailer_extra: str = "", root: int = 1) -> None:
    """objects[i] is the body of object i+1 (bytes). Writes a classic xref table."""
    out = bytearray(b"%PDF-1.4\n%\xe2\xe3\xcf\xd3\n")
    offsets = []
    for number, body in enumerate(objects, start=1):
        offsets.append(len(out))
        out += f"{number} 0 obj\n".encode() + body + b"\nendobj\n"
    xref = len(out)
    out += f"xref\n0 {len(objects) + 1}\n0000000000 65535 f \n".encode()
    for offset in offsets:
        out += f"{offset:010d} 00000 n \n".encode()
    out += f"trailer\n<< /Size {len(objects) + 1} /Root {root} 0 R {trailer_extra}>>\n".encode()
    out += f"startxref\n{xref}\n%%EOF\n".encode()
    with open(path, "wb") as handle:
        handle.write(out)


def corrupt(path: str) -> None:
    data = b"%PDF-1.4\n" + bytes(range(256)) * 8 + b"\nthis is not a pdf trailer"
    with open(path, "wb") as handle:
        handle.write(data)


def password(path: str) -> None:
    user, owner, perms = b"secret", b"owner", -4
    file_id = hashlib.md5(b"foliumnotes-password-fixture").digest()
    owner_key = hashlib.md5(pad(owner)).digest()[:5]
    o_value = rc4(owner_key, pad(user))
    key = hashlib.md5(pad(user) + o_value + perms.to_bytes(4, "little", signed=True) + file_id).digest()[:5]
    u_value = rc4(key, PAD)
    encrypt = (f"<< /Filter /Standard /V 1 /R 2 /Length 40 /O <{o_value.hex()}> /U <{u_value.hex()}> "
               f"/P {perms} >>").encode()
    objects = [
        b"<< /Type /Catalog /Pages 2 0 R >>",
        b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>",
    ]
    objects.append(encrypt)
    write_pdf(path, objects, trailer_extra=f"/Encrypt 4 0 R /ID [<{file_id.hex()}> <{file_id.hex()}>] ")


def pages200(path: str) -> None:
    count = 200
    objects = [b"<< /Type /Catalog /Pages 2 0 R >>",
               b"<< /Type /Pages /Kids [" + b" ".join(f"{3 + 2 * i} 0 R".encode() for i in range(count)) +
               f"] /Count {count} >>".encode()]
    for i in range(count):
        page_obj = 3 + 2 * i
        content_obj = page_obj + 1
        objects.append(f"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents {content_obj} 0 R >>".encode())
        r, g, b = (i * 37) % 256 / 255, (i * 91) % 256 / 255, (i * 53) % 256 / 255
        stream = (f"{r:.3f} {g:.3f} {b:.3f} rg 60 300 475 300 re f 0 0 0 RG 1 w "
                  f"60 660 m 535 660 l S 60 640 m 535 640 l S 60 620 m 535 620 l S "
                  f"BT /F1 1 Tf ET").encode()
        objects.append(f"<< /Length {len(stream)} >>\nstream\n".encode() + stream + b"\nendstream")
    write_pdf(path, objects)


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    corrupt(os.path.join(OUT, "corrupt.pdf"))
    password(os.path.join(OUT, "password.pdf"))
    pages200(os.path.join(OUT, "pages200.pdf"))
    print("written to", OUT)
