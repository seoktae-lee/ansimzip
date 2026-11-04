package kr.ansimzip.registry.parser;

/** 순위번호가 갑구·을구에서 겹치므로(예: 갑7 압류, 을7 임차권) 어느 구인지 같이 들고 다닌다. */
public enum RegistrySection {
    GAP,
    EUL
}
