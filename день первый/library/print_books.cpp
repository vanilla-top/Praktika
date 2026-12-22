#include "library.h"
#include <iostream>
#include <fstream>
#include <iomanip>
#include <filesystem>
#include <stdexcept>
using namespace std;

void Library::print_books(const string& query) const {
    bool found = false;
    for (size_t i = 0; i < books.size(); ++i) {
        const auto& b = books[i];
        if (b.title.find(query) == string::npos &&
            b.author.find(query) == string::npos) continue;
        found = true;
        cout << i + 1 << ". " << b.title << " — " << b.author << " | "
             << (b.reader.empty() ? "В наличии" : "На руках у: " + b.reader) << '\n';
    }
    if (!found) cout << "Книг не найдено.\n";
}
