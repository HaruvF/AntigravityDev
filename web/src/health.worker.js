import { Unzip, UnzipInflate } from "fflate";
import { healthReader } from "./health";
self.onmessage = async ({ data: file }) => {
  try {
    const parser = healthReader(),
      decoder = new TextDecoder();
    let found = false,
      complete = false;
    const zip = new Unzip((entry) => {
      if (found || !/(^|\/)export\.xml$/i.test(entry.name)) return;
      found = true;
      entry.ondata = (err, bytes, last) => {
        if (err) throw err;
        parser.push(decoder.decode(bytes, { stream: !last }));
        complete = last;
      };
      entry.start();
    });
    zip.register(UnzipInflate);
    for (let i = 0; i < file.size; i += 262144) {
      const bytes = new Uint8Array(
          await file.slice(i, i + 262144).arrayBuffer(),
        ),
        last = i + bytes.length >= file.size;
      if (/\.zip$/i.test(file.name)) {
        zip.push(bytes, last);
        if (complete) break;
      } else {
        parser.push(decoder.decode(bytes, { stream: !last }));
        complete = last;
      }
    }
    if (!complete) throw Error();
    self.postMessage(parser.result());
  } catch {
    self.postMessage(null);
  }
};
