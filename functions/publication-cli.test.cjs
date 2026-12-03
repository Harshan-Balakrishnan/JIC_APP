"use strict";
const {test}=require("node:test"),assert=require("node:assert/strict");
const {assertEmulatorTarget}=require("./tools/publish-catalogue-emulator.cjs");
test("only explicit loopback and synthetic emulator project are permitted",()=>{assert.doesNotThrow(()=>assertEmulatorTarget("127.0.0.1:8080","demo-jic-test"));for(const args of [["firestore.googleapis.com:443","demo-jic-test"],["127.0.0.1:8080","real-business"],[undefined,"demo-jic-test"]])assert.throws(()=>assertEmulatorTarget(...args));});
