#include "library.h"
#include <iostream>
#include <fstream>
#include <iomanip>
#include <filesystem>
#include <stdexcept>
using namespace std;

#include <cstdlib>
string ask(const string& prompt) {
    string s;
    while (true) {
        cout << prompt;
        if (!getline(cin, s)) exit(0);
        auto start = s.find_first_not_of(" \t\r");
        if (start != string::npos)
            return s.substr(start, s.find_last_not_of(" \t\r") - start + 1);
        cout << "Поле не может быть пустым.\n";
    }
}
