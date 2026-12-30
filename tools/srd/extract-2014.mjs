import { mustBe, write } from './files.mjs';
import { readLeftOut } from './left-out.mjs';

/** The Spanish one of the rules of 2014. */
const DOCUMENT = '75c42a82d627fd6c85e8929985157176c699e1ddbd2ca5d2bcbb58af17254651';
const FOLDER = new URL('../../src/main/resources/catalogue/srd-5.1-es/', import.meta.url);

const [, , file] = process.argv;
mustBe(file, DOCUMENT);
write(FOLDER, await readLeftOut(file));
